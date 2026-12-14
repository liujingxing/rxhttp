package com.example.httpsender

import android.net.Uri
import android.os.Build
import android.widget.TextView
import androidx.core.net.toUri
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.viewpager.widget.ViewPager
import com.example.httpsender.adapter.FragmentPageAdapter
import com.example.httpsender.entity.DownloadTask
import com.example.httpsender.fragment.*
import com.example.httpsender.kt.delete
import com.example.httpsender.kt.dimDelete
import com.example.httpsender.kt.dimQuery
import com.example.httpsender.kt.startActivity
import com.example.httpsender.parser.Android10DownloadFactory
import com.example.httpsender.utils.Preferences
import com.example.httpsender.view.ScaleTransitionPagerTitleView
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
        assertTrue(Platform.get().isAndroid)
        assertTrue(RxHttpPlugins.isInit())
        assertFalse(ExceptionHelper.isNetworkConnected(null))
        val url = "https://example.org/"
        val request = Param.get(url).buildRequest()
        assertEquals("get", request.url.queryParameter("method"))
        assertEquals("android", request.header("deviceType"))
        assertNull(Param.get(url).setAssemblyEnabled(false).buildRequest().header("deviceType"))
        assertNotNull(RxHttpPlugins.getOkHttpClient().sslSocketFactory)
    }

    // 页面创建后核对四个分页及其视图，切页时检查标题的缩放边界。
    @Test
    fun pageBindings() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val pager = activity.findViewById<ViewPager>(R.id.view_pager)
                val pages = pager.adapter as FragmentPageAdapter
                val types = listOf(RxJavaFragment::class.java, AwaitFragment::class.java,
                    FlowFragment::class.java, MultiDownloadFragment::class.java)
                assertEquals(types.size, pages.count)
                types.forEachIndexed { index, type ->
                    pager.setCurrentItem(index, false)
                    assertEquals(type, pages.getItem(index).javaClass)
                    assertNotNull(pages.getItem(index).view)
                }
                val title = ScaleTransitionPagerTitleView(activity)
                title.onLeave(0, 4, 1f, false)
                assertEquals(title.minScale, title.scaleX, 0f)
                title.onEnter(0, 4, 1f, true)
                assertEquals(1f, title.scaleY, 0f)
                val models = ViewModelProvider(activity)
                assertSame(models[MyViewModel::class.java], models[MyViewModel::class.java])
                Presenter(activity).test()
            }
        }
    }

    // 复用同一个列表行，确保每个状态都会重置按钮文案。
    @Test
    fun downloadRowStates() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val task = DownloadTask("https://example.org/file")
                val adapter = DownloadMultiAdapter(listOf(task))
                val holder = adapter.onCreateViewHolder(android.widget.FrameLayout(activity), 0)
                val labels = listOf("开始", "取消", "暂停", "继续下载", "已完成", "重新下载", "继续下载")
                labels.forEachIndexed { state, text ->
                    task.state = state
                    adapter.onBindViewHolder(holder, 0)
                    assertEquals(text, holder.itemView.findViewById<TextView>(R.id.bt_pause).text.toString())
                }
            }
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
        RxHttpPlugins.init(client).setResultDecoder { it.reversed() }
            .setCache(app.cacheDir.resolve("cache-test"), 1024 * 1024L)
            .setExcludeCacheKeys("time")
        assertEquals("abc", RxHttpPlugins.onResultDecoder("cba"))
        assertEquals(mapOf("id" to "2"), CacheUtil.excludeCacheKey(mapOf("time" to 1, "id" to "2")))
        val request = Param.get("https://example.org/").setAssemblyEnabled(false)
            .setCacheMode(rxhttp.wrapper.cache.CacheMode.ONLY_CACHE).setCacheKey("missing")
        val local = client.newBuilder().addInterceptor(
            rxhttp.wrapper.intercept.CacheInterceptor(request.cacheStrategy)
        ).addInterceptor { error("仅缓存模式不应发起网络请求") }.build()
        assertThrows(rxhttp.wrapper.exception.CacheReadFailedException::class.java) {
            local.newCall(request.buildRequest()).execute()
        }
    }

    // 检查应用和 Fragment 的启动扩展是否把参数交给目标页。
    @Test
    fun navigationExtras() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.startActivity(MainActivity::class) { putExtra("source", "activity") }
                val shadow = shadowOf(activity)
                assertEquals("activity", shadow.nextStartedActivity.getStringExtra("source"))
                val fragment = activity.supportFragmentManager.fragments.first()
                fragment.startActivity(MainActivity::class) { putExtra("source", "fragment") }
                assertEquals("fragment", shadow.nextStartedActivity.getStringExtra("source"))
                Tip.show("first")
                Tip.show("second", true)
                assertEquals("second", ShadowToast.getTextOfLatestToast())
            }
        }
    }

    // 加载独立工具栏宿主，确认标题同时同步到系统窗口和应用工具栏。
    @Test
    fun toolbarTitle() {
        org.robolectric.Robolectric.buildActivity(TestToolbar::class.java).use { controller ->
            val activity = controller.get()
            activity.setTheme(R.style.AppTheme)
            controller.setup()
            activity.setContentView(R.layout.main_activity)
            activity.title = "RxHttp"
            assertEquals("RxHttp", activity.findViewById<androidx.appcompat.widget.Toolbar>(R.id.toolbar).title)
        }
    }

    class TestToolbar : ToolBarActivity()

    // 只在模拟内容提供器中校验精确和模糊删除的筛选条件。
    @Test
    @Suppress("DEPRECATION") // Robolectric 4.16 通过历史操作记录暴露删除条件。
    fun mediaSelection() {
        val resolver = shadowOf(app.contentResolver)
        val target = "content://fixture/items".toUri()
        target.dimQuery(app, "image")
        target.dimDelete(app, "image")
        target.delete(app, "image")
        val deletes = resolver.statements.filterIsInstance<org.robolectric.shadows.ShadowContentResolver.DeleteStatement>()
        assertEquals(2, deletes.size)
        assertEquals("_display_name LIKE '%image%'", deletes.first().where)
        assertEquals("_display_name=?", deletes.last().where)
        assertArrayEquals(arrayOf("image"), deletes.last().selectionArgs)
    }

    // 模拟事件时间线，确保开始与结束事件都能写入 Android 日志。
    @Test
    fun eventLog() {
        val request = okhttp3.Request.Builder().url("https://example.org/").build()
        val call = RxHttpPlugins.getOkHttpClient().newCall(request)
        val listener = LoggingEventListener()
        listener.callStart(call)
        listener.callEnd(call)
        val logs = org.robolectric.shadows.ShadowLog.getLogsForTag("LJX")
        assertTrue(logs.any { it.msg.contains("callStart") })
        assertTrue(logs.any { it.msg.contains("callEnd") })
    }
}
