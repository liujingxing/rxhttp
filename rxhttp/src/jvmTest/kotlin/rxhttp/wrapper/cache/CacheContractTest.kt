package rxhttp.wrapper.cache

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.plugin
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.url
import io.ktor.http.Cookie
import io.ktor.http.Url
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import rxhttp.wrapper.cookie.CookieStore
import rxhttp.wrapper.http.RequestOptions
import rxhttp.wrapper.http.requestOptions
import rxhttp.wrapper.http.toHttpStatement

/**
 * - Author: liujingxing
 * - Date: 2026-12-14 16:09:23 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
class CacheContractTest {
    @get:Rule val folder = TemporaryFolder()

    // 策略副本独立修改，过期时长必须为正数。
    @Test
    fun strategyCopy() {
        val original = CacheStrategy(CacheMode.ONLY_CACHE, 100).apply { cacheKey = "first" }
        val copy = CacheStrategy(original)
        assertEquals(100L, copy.cacheValidTime)
        assertEquals("first", copy.cacheKey)
        copy.cacheMode = CacheMode.ONLY_NETWORK
        assertEquals(CacheMode.ONLY_CACHE, original.cacheMode)
        assertThrows(IllegalArgumentException::class.java) { copy.cacheValidTime = 0 }
        assertThrows(IllegalArgumentException::class.java) { CacheStrategy(CacheMode.ONLY_CACHE, -1) }
    }

    // Cookie 仅匹配同一主机和路径，删除后不再返回。
    @Test
    fun cookieScope() = runBlocking {
        val store = CookieStore()
        val url = Url("https://example.org/app/home")
        store.addCookie(url, Cookie("id", "1", path = "/app"))
        assertEquals("1", store.get(url).single().value)
        assertTrue(store.get(Url("https://example.org/other")).isEmpty())
        assertTrue(store.get(Url("https://other.org/app")).isEmpty())
        store.removeCookie(url)
        assertTrue(store.get(url).isEmpty())
    }

    // 用新实例重新读取磁盘条目，校验删除和清空的作用范围。
    @Test
    fun diskRoundTrip() = runBlocking {
        val path = folder.newFolder().path
        val request = HttpRequestBuilder().apply { url("https://example.org/api") }
        HttpClient(MockEngine { respond("persisted") }) {
            install(RxHttpCache) {
                directory = path
                maxSize = 65536
            }
        }.use { client ->
            // 仅读缓存模式不会调用网络端。
            suspend fun HttpClient.read(key: String, mode: CacheMode): String {
                request.requestOptions = RequestOptions(cacheStrategy = CacheStrategy(mode), cacheKey = key)
                return request.toHttpStatement(this).body<String>()
            }
            client.read("a", CacheMode.NETWORK_SUCCESS_WRITE_CACHE)
            client.read("b", CacheMode.NETWORK_SUCCESS_WRITE_CACHE)
            client.config { }.use { reopened ->
                val restored = reopened.plugin(RxHttpCache).store
                restored.remove("a")
                assertTrue(restored.size() > 0)
                assertEquals("persisted", reopened.read("b", CacheMode.ONLY_CACHE))
                restored.removeAll()
                assertEquals(0L, restored.size())
            }
        }
    }
}
