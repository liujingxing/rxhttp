package rxhttp.wrapper.cache

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.logging.Logger
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.get
import io.ktor.client.request.url
import io.ktor.client.statement.HttpStatement
import io.ktor.client.statement.bodyAsChannel
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.ByteArrayContent
import io.ktor.serialization.kotlinx.json.json
import io.ktor.utils.io.ByteChannel
import io.ktor.utils.io.readAvailable
import io.ktor.utils.io.writeFully
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlinx.io.files.SystemTemporaryDirectory
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import rxhttp.wrapper.exception.CacheReadFailedException
import rxhttp.wrapper.http.RequestOptions
import rxhttp.wrapper.http.RxHttpLogging
import rxhttp.wrapper.http.requestOptions
import rxhttp.wrapper.http.toHttpStatement
import rxhttp.wrapper.param.Param
import rxhttp.wrapper.utils.BuildUtil

/**
 * - Author: liujingxing
 * - Date: 2026-12-11 18:04:21 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
class CacheStoreTest {
    // 验证缓存策略的读取顺序和过期边界。
    @Test
    fun cacheModesUseTheExpectedSourceAndRespectExpiry() = runTest {
        withStore { store, advance ->
            val requestUrl = "https://example.test/resources"
            val request = HttpRequestBuilder().apply { url(requestUrl) }
            var networkCount = 0
            var networkFails = false
            HttpClient(MockEngine {
                networkCount++
                // 模拟断网以检查缓存回退。
                if (networkFails) throw IOException("offline")
                respond("r$networkCount")
            }) { install(RxHttpCache) { this.store = store } }.use { client ->
                // 用相同请求比较各缓存模式的读取结果。
                suspend fun execute(mode: CacheMode, validTime: Long = Long.MAX_VALUE): String =
                    client.cached(request, CacheStrategy(mode, validTime)).body<String>()

                assertEquals("r1", execute(CacheMode.ONLY_NETWORK))
                assertFailsWith<CacheReadFailedException> { execute(CacheMode.ONLY_CACHE) }
                assertEquals("r2", execute(CacheMode.READ_CACHE_FAILED_REQUEST_NETWORK))
                assertEquals("r2", execute(CacheMode.READ_CACHE_FAILED_REQUEST_NETWORK))
                assertEquals("r2", execute(CacheMode.ONLY_CACHE))
                assertEquals("r3", execute(CacheMode.NETWORK_SUCCESS_WRITE_CACHE))
                networkFails = true
                assertEquals("r3", execute(CacheMode.REQUEST_NETWORK_FAILED_READ_CACHE))
                advance(1000)
                assertFailsWith<CacheReadFailedException> { execute(CacheMode.ONLY_CACHE, validTime = 10) }
            }
        }
    }

    // 两个客户端复用同一构造器时，存储、策略、有效期和字段排除互不影响。
    @Test
    fun clientDefaultsAndRequestOverridesAreIndependent() = runTest {
        withStore { firstStore, advance ->
            withStore { secondStore, _ ->
                var count = 0
                val url = "https://example.test/items"
                val param = Param.get(url).addQuery("time", 1).addQuery("id", 2)
                val original = param.buildRequest()
                val changed = param.setQuery("time", 2).buildRequest()
                HttpClient(MockEngine { respond("r${++count}") }) {
                    install(RxHttpCache) {
                        store = firstStore
                        cacheMode = CacheMode.READ_CACHE_FAILED_REQUEST_NETWORK
                        cacheValidTime = 100
                        excludeCacheKeys("time")
                    }
                }.use { first ->
                    HttpClient(MockEngine { respond("r${++count}") }) {
                        install(RxHttpCache) {
                            store = secondStore
                            cacheMode = CacheMode.READ_CACHE_FAILED_REQUEST_NETWORK
                        }
                    }.use { second ->
                        assertEquals("r1", original.toHttpStatement(first).body<String>())
                        assertEquals("r1", changed.toHttpStatement(first).body<String>())
                        assertEquals("r2", original.toHttpStatement(second).body<String>())
                        assertEquals("r3", changed.toHttpStatement(second).body<String>())
                        val bypass = param.setCacheMode(CacheMode.ONLY_NETWORK).buildRequest()
                        assertEquals("r4", bypass.toHttpStatement(first).body<String>())
                        val onlyCache = param.setCacheMode(CacheMode.ONLY_CACHE).buildRequest()
                        assertEquals("r1", onlyCache.toHttpStatement(first).body<String>())
                        advance(101)
                        assertFailsWith<CacheReadFailedException> { onlyCache.toHttpStatement(first).body<String>() }
                        val longer = Param.get(url).addQuery("id", 2).setCacheValidTime(200).buildRequest()
                        assertEquals("r1", longer.toHttpStatement(first).body<String>())
                        assertEquals("r5", original.toHttpStatement(first).body<String>())
                        assertEquals("r2", original.toHttpStatement(second).body<String>())
                    }
                }
            }
        }
    }

    // 同一地址和字段不能让删除请求或其他正文类型复用创建请求的结果。
    @Test
    fun automaticKeysSeparateMethodsAndBodyTypes() = runTest {
        withStore { cache, _ ->
            val url = "https://example.test/items"
            var calls = 0
            HttpClient(MockEngine { respond("${it.method.value} ${++calls}") }) {
                install(ContentNegotiation) { json() }
                install(RxHttpCache) {
                    store = cache
                    cacheMode = CacheMode.READ_CACHE_FAILED_REQUEST_NETWORK
                }
            }.use { client ->
                // 通过网络计数区分真正的发送与缓存命中。
                suspend fun read(param: Param<*>) = param.buildRequest().toHttpStatement(client).body<String>()

                assertEquals("POST 1", read(Param.postJson(url).add("id", 1)))
                assertEquals("DELETE 2", read(Param.deleteJson(url).add("id", 1)))
                assertEquals("POST 1", read(Param.postJson(url).add("id", 1)))
                assertEquals("POST 3", read(Param.postForm(url).add("json", """{"id":1}""")))
                assertNotEquals(Param.get(url).cacheKey, Param.head(url).cacheKey)
                assertNotEquals(Param.postForm(url).cacheKey, Param.putForm(url).cacheKey)
                assertNotEquals(Param.postJsonArray(url).cacheKey, Param.patchJsonArray(url).cacheKey)
            }
        }
    }

    // 刷新失败时原样返回错误，不能替换已有成功结果或创建错误条目。
    @Test
    fun httpErrorsDoNotPopulateOrReplaceCache() = runTest {
        withStore { cache, _ ->
            val url = "https://example.test/items"
            var status = HttpStatusCode.OK
            HttpClient(MockEngine { respond(status.description, status) }) {
                install(RxHttpCache) { store = cache }
            }.use { client ->
                // 每次创建新请求，验证磁盘上的状态。
                fun request(path: String, mode: CacheMode) =
                    Param.get(path).setCacheMode(mode).buildRequest().toHttpStatement(client)

                val refresh = CacheMode.NETWORK_SUCCESS_WRITE_CACHE
                assertEquals("OK", request(url, refresh).body<String>())
                status = HttpStatusCode.InternalServerError
                request(url, refresh).execute {
                    assertEquals(status, it.status)
                    assertEquals(status.description, it.bodyAsText())
                }
                assertEquals("OK", request(url, CacheMode.ONLY_CACHE).body<String>())
                status = HttpStatusCode.NotFound
                assertEquals(status.description, request("$url/1", refresh).body<String>())
                assertFailsWith<CacheReadFailedException> { request("$url/1", CacheMode.ONLY_CACHE).body<String>() }
            }
        }
    }

    // 分片不参与自动摘要，显式和继承的缓存策略都必须要求业务键。
    @Test
    fun multipartRequiresExplicitKeyOnlyWhenCaching() = runTest {
        withStore { cache, _ ->
            var calls = 0
            HttpClient(MockEngine { respond("r${++calls}") }) {
                install(RxHttpCache) {
                    store = cache
                    cacheMode = CacheMode.READ_CACHE_FAILED_REQUEST_NETWORK
                }
            }.use { client ->
                // 同名文件内容不同，调用方用不同的键隔离上传结果。
                fun upload(value: String) = Param.postForm("https://example.test/upload")
                    .addPart(BuildUtil.part("file", "item", ByteArrayContent(value.encodeToByteArray())))

                assertFailsWith<IllegalStateException> { upload("a").buildRequest().toHttpStatement(client) }
                assertFailsWith<IllegalStateException> { upload("a").setCacheMode(CacheMode.ONLY_CACHE).buildRequest() }
                assertEquals("r1", upload("a").setCacheMode(CacheMode.ONLY_NETWORK).buildRequest()
                    .toHttpStatement(client).body<String>())
                assertEquals("r2", upload("a").setCacheKey("a").buildRequest().toHttpStatement(client).body<String>())
                assertEquals("r3", upload("b").setCacheKey("b").buildRequest().toHttpStatement(client).body<String>())
                assertEquals("r2", upload("a").setCacheKey("a").buildRequest().toHttpStatement(client).body<String>())
            }
        }
    }

    // 延迟应用客户端排除规则时，嵌套集合必须和已构建的正文保持一致。
    @Test
    fun jsonKeysRetainNestedBodySnapshot() {
        val url = "https://example.test/items"
        for (param in listOf(Param.postJson(url), Param.postJsonArray(url))) {
            val ids = mutableListOf(1)
            val values = mutableListOf(JsonPrimitive(1))
            param.add("data", mapOf("ids" to ids, "values" to JsonArray(values))).add("time", 1)
            val request = param.buildRequest()
            val key = checkNotNull(request.requestOptions.cacheKeyFactory)
            val original = param.cacheKey
            val filtered = key(setOf("time"))
            val body = request.body.toString()
            ids.add(2)
            values.add(JsonPrimitive(2))
            assertEquals(body, request.body.toString())
            assertEquals(original, key(emptySet()))
            assertEquals(filtered, key(setOf("time")))
            assertNotEquals(param.cacheKey, key(emptySet()))
        }
    }

    // 表单和动态 JSON 都使用所选客户端的字段排除规则。
    @Test
    fun exclusionAppliesToFormsAndDynamicJson() {
        val url = "https://example.test/items"
        for (param in listOf(Param.postForm(url), Param.postJson(url), Param.postJsonArray(url))) {
            param.add("time", "old")
            val key = checkNotNull(param.buildRequest().requestOptions.cacheKeyFactory)
            assertNotEquals(key(emptySet()), key(setOf("time")))
            assertEquals(key(emptySet()), param.buildCacheKey())
        }
    }

    // 过滤地址原有参数以及追加项，保留同名值和编码，显式键跳过计算。
    @Test
    fun automaticKeysUseUrlSnapshot() {
        val param = Param.get("https://example.test/?time=1")
            .addQuery("time", 2).addQuery("q", "a&b").addQuery("q", "x")
        val request = param.buildRequest()
        param.setQuery("q", "changed")
        val key = checkNotNull(request.requestOptions.cacheKeyFactory)
        assertEquals("GET https://example.test/?q=a%26b&q=x", key(setOf("time")))
        assertEquals(null, param.setCacheKey("manual").buildRequest().requestOptions.cacheKeyFactory)
        assertEquals(null, param.setCacheKey(null).setCacheMode(CacheMode.ONLY_NETWORK)
            .buildRequest().requestOptions.cacheKeyFactory)
    }

    // 安装缓存插件需要完整的存储配置和正数有效期。
    @Test
    fun invalidPluginConfigurationIsRejected() {
        assertFailsWith<IllegalArgumentException> { RxHttpCache.prepare {} }
        assertFailsWith<IllegalArgumentException> { RxHttpCache.prepare { directory = "cache" } }
        assertFailsWith<IllegalArgumentException> { RxHttpCache.prepare { cacheValidTime = 0 } }
    }

    // 改写地址的单次请求不得覆盖原请求的缓存。
    @Test
    fun perCallUrlHasIndependentCacheKey() = runTest {
        withStore { cache, _ ->
            HttpClient(MockEngine { respond(it.url.encodedPath) }) {
                install(RxHttpCache) { store = cache }
            }.use { client ->
                val request = Param.get("https://example.test/first")
                    .setCacheMode(CacheMode.READ_CACHE_FAILED_REQUEST_NETWORK).buildRequest()
                assertEquals("/first", request.toHttpStatement(client).body<String>())
                val changed = request.toHttpStatement(client) { url("https://example.test/second") }
                assertEquals("/second", changed.body<String>())
                assertEquals("/first", request.toHttpStatement(client).body<String>())
            }
        }
    }

    // 两种插件安装顺序都要记录命中和异常，原生请求应完全绕过。
    @Test
    fun cacheAndLoggingRemainIndependent() = runTest {
        for (cacheFirst in listOf(true, false)) {
            withStore { cache, _ ->
                val events = mutableListOf<String>()
                var requests = 0
                HttpClient(MockEngine { respond("r${++requests}") }) {
                    // 两轮测试分别在日志之前、之后安装缓存。
                    if (cacheFirst) install(RxHttpCache) { store = cache }
                    install(RxHttpLogging) {
                        logger = object : Logger {
                            // 保存日志以检查命中时是否重复记录。
                            override fun log(message: String) { events += message }
                        }
                    }
                    // 后安装缓存时也应记录命中。
                    if (!cacheFirst) install(RxHttpCache) { store = cache }
                }.use { client ->
                    val address = "https://example.test/cache"
                    val request = HttpRequestBuilder().apply { url(address) }
                    val onlyCache = CacheStrategy(CacheMode.ONLY_CACHE)
                    assertFailsWith<CacheReadFailedException> { client.cached(request, onlyCache).body<String>() }
                    assertEquals(2, events.size)
                    events.clear()
                    val write = CacheStrategy(CacheMode.NETWORK_SUCCESS_WRITE_CACHE)
                    assertEquals("r1", client.cached(request, write).body<String>())
                    assertEquals("r1", client.cached(request, onlyCache).body<String>())
                    assertEquals("r2", client.get(address).bodyAsText())
                    assertEquals(4, events.size)
                }
            }
        }
    }

    // 确认未读完的响应不会覆盖有效副本。
    @Test
    fun anIncompleteNetworkBodyCannotReplaceTheCacheEntry() = runTest {
        withStore { store, _ ->
            val requestUrl = "https://example.test/resources"
            val request = HttpRequestBuilder().apply { url(requestUrl) }
            val strategy = CacheStrategy(CacheMode.NETWORK_SUCCESS_WRITE_CACHE)
            val original = "original"
            val unfinishedBody = ByteChannel(autoFlush = true)
            unfinishedBody.writeFully(byteArrayOf(42))
            var sendUnfinishedBody = false
            HttpClient(MockEngine {
                // 切换完整响应与提前中止的响应。
                if (sendUnfinishedBody) respond(unfinishedBody) else respond(original)
            }) { install(RxHttpCache) { this.store = store } }.use { client ->
                val statement = client.cached(request, strategy)
                statement.execute { it.bodyAsText() }
                sendUnfinishedBody = true
                statement.execute { response -> assertEquals(1, response.bodyAsChannel().readAvailable(ByteArray(1))) }
                val cached = client.cached(request, CacheStrategy(CacheMode.ONLY_CACHE)).body<String>()
                assertEquals(original, cached)
            }
        }
    }

    // 直接通过可重复执行的 Ktor 语句验证各缓存策略，隔离全局缓存。
    private fun HttpClient.cached(request: HttpRequestBuilder, strategy: CacheStrategy): HttpStatement {
        request.requestOptions = RequestOptions(cacheStrategy = strategy)
        return request.toHttpStatement(this)
    }

    // 隔离测试目录并提供可控时钟。
    @OptIn(ExperimentalUuidApi::class)
    private suspend fun withStore(block: suspend (CacheStore, (Long) -> Unit) -> Unit) {
        val directory = Path(SystemTemporaryDirectory, "rxhttp-test-${Uuid.random()}")
        var now = 1_000L
        val store = CacheStore(directory.toString(), 128_000) { now }
        try {
            block(store) { now += it }
        } finally {
            store.removeAll()
            SystemFileSystem.delete(Path(directory, "rxhttp-v4"), mustExist = false)
            SystemFileSystem.delete(directory, mustExist = false)
        }
    }
}
