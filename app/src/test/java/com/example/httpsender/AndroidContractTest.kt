package com.example.httpsender

import android.content.ContentProvider
import android.content.ContentValues
import android.database.MatrixCursor
import android.net.Uri
import android.os.Build
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.ComposeView
import androidx.core.graphics.ColorUtils
import androidx.core.net.toUri
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import com.example.httpsender.entity.DownloadTask
import com.example.httpsender.entity.Url
import com.example.httpsender.requests.AwaitRequests
import com.example.httpsender.requests.FlowRequests
import com.example.httpsender.requests.RequestAction
import com.example.httpsender.requests.RxJavaRequests
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import com.example.httpsender.kt.delete
import com.example.httpsender.kt.dimDelete
import com.example.httpsender.kt.dimQuery
import com.example.httpsender.kt.startActivity
import com.example.httpsender.parser.Android10DownloadFactory
import com.example.httpsender.utils.Preferences
import com.example.httpsender.vm.*
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID
import okhttp3.RequestBody.Companion.toRequestBody
import okio.Buffer
import okio.buffer
import okio.sink
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.Robolectric
import org.robolectric.shadows.ShadowLog
import org.robolectric.shadows.ShadowToast
import rxhttp.Platform
import rxhttp.RxHttpPlugins
import rxhttp.wrapper.callback.ProgressCallbackHelper
import rxhttp.wrapper.entity.UriRequestBody
import rxhttp.wrapper.param.Param
import rxhttp.wrapper.progress.ProgressRequestBody
import rxhttp.wrapper.utils.*

/**
 * - Author: liujingxing
 * - Date: 2026-12-14 16:12:23 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class AndroidContractTest {
    private val app = AppHolder.getInstance()

    // 验证应用初始化和全局参数装配，不向外部服务发送请求。
    @Test
    fun applicationSetup() {
        assertTrue(Platform.get().isAndroid())
        assertTrue(RxHttpPlugins.isInit())
        assertFalse(ExceptionHelper.isNetworkConnected(null))
        val url = "https://example.org/"
        val request = Param.get(url).buildRequest()
        assertEquals("get", request.url.queryParameter("method"))
        assertEquals("android", request.header("deviceType"))
        assertNull(Param.get(url).setAssemblyEnabled(false).buildRequest().header("deviceType"))
        assertNotNull(RxHttpPlugins.getOkHttpClient().sslSocketFactory)
    }

    // 宿主应挂载 Compose 内容，并在同一生命周期内复用 ViewModel。
    @Test
    fun pageBindings() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val content = activity.findViewById<android.view.ViewGroup>(android.R.id.content)
                assertTrue(content.getChildAt(0) is ComposeView)
                val models = ViewModelProvider(activity)
                assertSame(models[MyViewModel::class.java], models[MyViewModel::class.java])
                Presenter(activity).test()
            }
        }
    }

    // 日间模式应保持浅色表面和可读的深色正文。
    @Test
    @Config(qualifiers = "notnight")
    fun lightTheme() = verifyTheme(false)

    // 夜间模式应同时切换 Material 表面和示例专属的资源颜色。
    @Test
    @Config(qualifiers = "night")
    fun darkTheme() = verifyTheme(true)

    // 在实际宿主中读取主题，防止预览与应用采用不同的调色板。
    private fun verifyTheme(dark: Boolean) {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                lateinit var scheme: androidx.compose.material3.ColorScheme
                val view = ComposeView(activity)
                view.setContent {
                    RxHttpTheme { scheme = MaterialTheme.colorScheme }
                }
                activity.setContentView(view)
                val text = scheme.onSurface.toArgb()
                val tabs = scheme.primaryContainer.toArgb()
                val log = scheme.surfaceVariant.toArgb()
                val buttons = scheme.surfaceContainer.toArgb()
                for (background in listOf(scheme.surface.toArgb(), log, buttons)) {
                    assertEquals(dark, ColorUtils.calculateLuminance(background) < 0.5)
                    assertTrue(ColorUtils.calculateContrast(text, background) >= 4.5)
                }
                assertTrue(ColorUtils.calculateContrast(scheme.onPrimaryContainer.toArgb(), tabs) >= 4.5)
                assertTrue(ColorUtils.calculateContrast(activity.getColor(R.color.inactive_tab), tabs) >= 4.5)
                assertTrue(ColorUtils.calculateContrast(scheme.secondary.toArgb(), scheme.surface.toArgb()) >= 3.0)
            }
        }
    }

    // 同一个可观察任务切换状态时，行操作应同步更新。
    @Test
    fun downloadRowStates() {
        val task = DownloadTask("https://example.org/file")
        val labels = listOf("开始", "取消", "暂停", "继续下载", "已完成", "重新下载", "继续下载")
        labels.forEachIndexed { state, text ->
            task.state = state
            assertEquals(text, task.rowLabels().second)
        }
    }

    // 用专属 URL 验证三种下载队列对重复任务的合并和已完成状态恢复。
    @Test
    fun restoreCompletedTask() {
        val file = File.createTempFile("task", ".bin", app.cacheDir)
        val url = "https://example.org/" + UUID.randomUUID()
        val hash = okio.ByteString.of(*url.toByteArray()).md5().hex()
        val queues = listOf(MultiTaskDownloader.allTask, MultiTaskAwaitDownloader.allTask, MultiTaskFlowDownloader.allTask)
        try {
            file.writeText("done")
            Preferences.setValue(hash, file.length())
            val adders = listOf(MultiTaskDownloader::addTasks, MultiTaskAwaitDownloader::addTasks,
                MultiTaskFlowDownloader::addTasks)
            adders.forEachIndexed { index, add ->
                val task = DownloadTask(url).apply { localPath = file.path }
                add(arrayListOf(task, DownloadTask(url)))
                val restored = queues[index].single { it.url == url }
                assertEquals(MultiTaskDownloader.COMPLETED, restored.state)
                assertEquals(1f, restored.progress, 0f)
            }
        } finally {
            queues.forEach { it.removeAll { task -> task.url == url } }
            Preferences.getEditor().remove(hash).commit()
            file.delete()
        }
    }

    // 文件 URI 的长度、名称和续传后的实际字节必须一致。
    @Test
    fun uriUpload() {
        val file = File.createTempFile("upload", ".bin", app.cacheDir)
        try {
            file.writeText("abcdef")
            val uri = Uri.fromFile(file)
            assertEquals(file.name, uri.displayName(app))
            assertEquals(6L, uri.length(app))
            val body = UriRequestBody(app, uri, 2, null)
            val sink = Buffer()
            body.writeTo(sink)
            assertEquals(4L, body.contentLength())
            assertEquals("cdef", sink.readUtf8())
            assertEquals(-1L, (null as Uri?).length(app))
        } finally {
            file.delete()
        }
    }

    // Android 10 起可查询 Downloads 集合，随机文件名用于验证未命中。
    @Test
    fun missingMedia() {
        // 若模拟环境降到 Android 10 以下，明确报告配置错误，避免误测旧版文件路径。
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            error("Downloads 集合需要 API 29 或更高版本")
        }
        val target = Android10DownloadFactory(app, UUID.randomUUID().toString())
        assertNull(target.query())
        assertNull(target.getInsertUri().query(app, "", "Download"))
    }

    // 预读缓冲区不能触发上传回调，实际写入即使未达到节流间隔也必须通知完成。
    @Test
    fun progressAndPreview() {
        val events = mutableListOf<Pair<Long, Long>>()
        val helper = ProgressCallbackHelper(60000) { current, total, _ -> events.add(current to total) }
        val body = ProgressRequestBody("abc".toRequestBody(), helper)
        body.writeTo(Buffer())
        assertTrue(events.isEmpty())
        val output = ByteArrayOutputStream()
        body.writeTo(output.sink().buffer())
        assertEquals("abc", output.toString("UTF-8"))
        assertEquals(listOf(3L to 3L), events)
        helper.onStart(10)
        helper.onProgress(2, -1)
        helper.onProgress(-1, -1)
        assertEquals(12L to 12L, events.last())
    }

    // 嵌套对象和控制字符经过序列化后应能还原。
    @Test
    fun nestedJson() {
        val text = JSONStringer().write(mapOf("k" to listOf("a\nb", true))).toString()
        val values = org.json.JSONObject(text).getJSONArray("k")
        assertEquals("a\nb", values.getString(0))
        assertTrue(values.getBoolean(1))
    }

    // 通过真实的应用插件管线验证解码与缓存未命中，隔离在 Robolectric 沙箱内。
    @Test
    fun pluginsAndCacheMiss() {
        val client = RxHttpPlugins.getOkHttpClient()
        val plugins = RxHttpPlugins.init(client).setResultDecoder { it.reversed() }
            .setCache(app.cacheDir.resolve("cache-test"), 1024 * 1024L)
            .setExcludeCacheKeys("time")
        try {
            assertEquals("abc", RxHttpPlugins.onResultDecoder("cba"))
        } finally {
            // Robolectric 会复用运行环境，后续请求必须读取未经反转的 JSON。
            plugins.setResultDecoder(null)
        }
        assertEquals(mapOf("id" to "2"), CacheUtil.excludeCacheKey(mapOf("time" to 1, "id" to "2")))
        val request = Param.get("https://example.org/").setAssemblyEnabled(false)
            .setCacheMode(rxhttp.wrapper.cache.CacheMode.ONLY_CACHE).setCacheKey("missing")
        val local = client.newBuilder().addInterceptor(
            rxhttp.wrapper.intercept.CacheInterceptor(request.getCacheStrategy())
        ).addInterceptor { error("仅缓存模式不应发起网络请求") }.build()
        assertThrows(rxhttp.wrapper.exception.CacheReadFailedException::class.java) {
            local.newCall(request.buildRequest()).execute()
        }
    }

    // 检查Activity 启动扩展是否把参数交给目标页。
    @Test
    fun navigationExtras() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.startActivity(MainActivity::class) { putExtra("source", "activity") }
                val shadow = shadowOf(activity)
                assertEquals("activity", shadow.nextStartedActivity.getStringExtra("source"))
                Tip.show("first")
                Tip.show("second", true)
                assertEquals("second", ShadowToast.getTextOfLatestToast())
            }
        }
    }

    // 通过页面使用的动作分发请求，检查日志内容和清空行为。
    @Test
    fun requestActions() = runBlocking {
        MockWebServer().use { server ->
            val original = Url.baseUrl
            try {
                Url.baseUrl = server.url("/").toString()
                server.enqueue(MockResponse().setBody("""{"errorCode":0,"data":{"curPage":7}}"""))
                val await = AwaitRequests(app)
                val flow = FlowRequests(app)
                await.execute(RequestAction.SendGet)
                server.enqueue(MockResponse().setBody("""{"errorCode":0,"data":{"curPage":8}}"""))
                flow.execute(RequestAction.SendGet)
                assertEquals(7, org.json.JSONObject(await.result).getInt("curPage"))
                assertEquals(8, org.json.JSONObject(flow.result).getInt("curPage"))
                await.clear()
                assertEquals("", await.result)
                assertTrue(flow.result.isNotEmpty())
            } finally {
                Url.baseUrl = original
            }
        }
    }

    // RxJava 页的 GET 操作在宿主生命周期内发送，保留无值参数和空字符串的区别。
    @Test
    fun rxJavaRequestAction() {
        MockWebServer().use { server ->
            val original = Url.baseUrl
            try {
                Url.baseUrl = server.url("/").toString()
                server.enqueue(MockResponse().setBody("""{"errorCode":0,"data":{"datas":[]}}"""))
                ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                    scenario.onActivity { activity ->
                        runBlocking { RxJavaRequests(activity, activity).execute(RequestAction.SendGet) }
                    }
                    val request = checkNotNull(server.takeRequest(5, java.util.concurrent.TimeUnit.SECONDS))
                    val url = checkNotNull(request.requestUrl)
                    assertEquals("/article/list/0/json", url.encodedPath)
                    assertTrue("aa" in url.queryParameterNames)
                    assertNull(url.queryParameter("aa"))
                    assertEquals("", url.queryParameter("bb"))
                }
            } finally {
                Url.baseUrl = original
            }
        }
    }

    // 记录传给提供器的真实条件，测试不会访问系统媒体库。
    class MediaProvider : ContentProvider() {
        var rows = MatrixCursor(arrayOf("_display_name"))
        var filter: String? = null
        var args: List<String> = emptyList()

        // 使用测试预置的游标，无需初始化数据库。
        override fun onCreate() = true

        // 保留查询参数，交由调用方读取并关闭游标。
        override fun query(uri: Uri, projection: Array<out String>?, selection: String?,
                           selectionArgs: Array<out String>?, sortOrder: String?): MatrixCursor {
            filter = selection
            args = selectionArgs.orEmpty().toList()
            return rows
        }

        // 只记录删除条件，不执行真实删除。
        override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int {
            filter = selection
            args = selectionArgs.orEmpty().toList()
            return 0
        }

        // 测试数据没有关联的 MIME 类型。
        override fun getType(uri: Uri): String? = null

        // 拒绝未预期的写入。
        override fun insert(uri: Uri, values: ContentValues?): Uri = error("Unexpected insert")

        // 拒绝未预期的更新。
        override fun update(uri: Uri, values: ContentValues?, selection: String?,
                            selectionArgs: Array<out String>?): Int = error("Unexpected update")
    }

    // 乱序返回完整列，验证按列名取值并正确绑定含引号的文件名。
    @Test
    fun mediaMetadata() {
        val provider = Robolectric.setupContentProvider(MediaProvider::class.java, "fixture")
        provider.rows = MatrixCursor(arrayOf("_display_name", "_id", "_data", "_size", "date_added", "date_modified"))
        provider.rows.addRow(arrayOf("it's.png", "17", "/images/17", "1024", "11", "12"))
        "content://fixture/items".toUri().dimQuery(app, "it's")
        assertEquals("_display_name LIKE ?", provider.filter)
        assertEquals(listOf("%it's%"), provider.args)
        assertEquals("id=17  size=1024  name=it's.png  data=/images/17  dateAdded=11  dateModified=12",
            ShadowLog.getLogsForTag("LJX").last().msg)
        assertTrue(provider.rows.isClosed)
    }

    // 只提供名称时仍能遍历所有行，空结果也必须释放游标。
    @Test
    fun missingMediaColumns() {
        val target = "content://fixture/items".toUri()
        val provider = Robolectric.setupContentProvider(MediaProvider::class.java, "fixture")
        provider.rows.addRow(arrayOf("image1"))
        provider.rows.addRow(arrayOf("image2"))
        target.dimQuery(app, "image")
        val logs = ShadowLog.getLogsForTag("LJX")
        assertTrue(logs.any { it.msg.contains("name=image1") })
        assertEquals("id=null  size=null  name=image2  data=null  dateAdded=null  dateModified=null", logs.last().msg)
        assertTrue(provider.rows.isClosed)

        provider.rows = MatrixCursor(arrayOf("_display_name"))
        val before = logs.size
        target.dimQuery(app, "missing")
        assertEquals(before, ShadowLog.getLogsForTag("LJX").size)
        assertTrue(provider.rows.isClosed)
    }

    // 模糊删除使用名称片段，精确删除要求整个名称匹配。
    @Test
    fun mediaSelection() {
        val provider = Robolectric.setupContentProvider(MediaProvider::class.java, "fixture")
        val target = "content://fixture/items".toUri()
        target.dimDelete(app, "image")
        assertEquals("_display_name LIKE ?", provider.filter)
        assertEquals(listOf("%image%"), provider.args)
        target.delete(app, "image")
        assertEquals("_display_name=?", provider.filter)
        assertEquals(listOf("image"), provider.args)
    }

    // 模拟事件时间线，确保开始与结束事件都能写入 Android 日志。
    @Test
    fun eventLog() {
        val request = okhttp3.Request.Builder().url("https://example.org/").build()
        val call = RxHttpPlugins.getOkHttpClient().newCall(request)
        val listener = LoggingEventListener()
        listener.callStart(call)
        listener.callEnd(call)
        val logs = ShadowLog.getLogsForTag("LJX")
        assertTrue(logs.any { it.msg.contains("callStart") })
        assertTrue(logs.any { it.msg.contains("callEnd") })
    }
}
