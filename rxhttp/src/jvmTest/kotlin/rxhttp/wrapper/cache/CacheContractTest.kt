package rxhttp.wrapper.cache

import okhttp3.Cookie
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import rxhttp.wrapper.cookie.CookieStore
import rxhttp.wrapper.cookie.ICookieJar
import rxhttp.wrapper.utils.CacheUtil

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
        assertNull(CacheUtil.excludeCacheKey(null as Map<String, String>?))
    }

    // 内存 Cookie 仅匹配当前主机下的适用路径，删除后不应再发送。
    @Test
    fun cookieScope() {
        val url = "https://example.org/app/home".toHttpUrl()
        val store: ICookieJar = CookieStore()
        val cookie = Cookie.Builder().name("id").value("1").domain(url.host).path("/app").build()
        store.saveFromResponse(url, listOf(cookie))
        assertEquals(listOf(cookie), store.loadForRequest(url))
        assertTrue(store.loadForRequest(url.resolve("/other")!!).isEmpty())
        store.removeCookie(url)
        assertTrue(store.loadForRequest(url).isEmpty())
        assertThrows(IllegalArgumentException::class.java) { CookieStore(null, false) }
    }

    // 完整读取网络正文后才能提交磁盘快照，并验证协商字段与缓存键。
    @Test
    fun diskRoundTrip() {
        MockWebServer().use { server ->
            server.enqueue(MockResponse().addHeader("Vary", "Accept-Language").setBody("cached"))
            val request = Request.Builder().url(server.url("/page")).header("Accept-Language", "zh").build()
            CacheManager(folder.newFolder(), 1024 * 1024L).use { manager ->
                val cache: InternalCache = manager.internalCache
                assertNull(cache.get(request, "page"))
                OkHttpClient().newCall(request).execute().use { response ->
                    val vary = HeadersVary.varyHeaders(response)
                    assertTrue(HeadersVary.varyMatches(response, vary, request))
                    val other = request.newBuilder().header("Accept-Language", "en").build()
                    assertFalse(HeadersVary.varyMatches(response, vary, other))
                    cache.put(response, "page").use { assertEquals("cached", it.body.string()) }
                }
                manager.flush()
                cache.get(request, "page")!!.use { assertEquals("cached", it.body.string()) }
                cache.remove("page")
                assertNull(cache.get(request, "page"))
            }
        }
    }
}
