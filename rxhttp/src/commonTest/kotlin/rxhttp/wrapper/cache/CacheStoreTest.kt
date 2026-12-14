package rxhttp.wrapper.cache

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.logging.Logger
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.get
import io.ktor.client.request.url
import io.ktor.client.statement.HttpStatement
import io.ktor.client.statement.bodyAsChannel
import io.ktor.client.statement.bodyAsText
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
import rxhttp.wrapper.exception.CacheReadFailedException
import rxhttp.wrapper.http.RequestOptions
import rxhttp.wrapper.http.RxHttpLogging
import rxhttp.wrapper.http.requestOptions
import rxhttp.wrapper.http.toHttpStatement
import rxhttp.wrapper.param.Param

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
        assertEquals("https://example.test/?q=a%26b&q=x", key(setOf("time")))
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
