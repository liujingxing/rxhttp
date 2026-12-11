@file:Suppress("INVISIBLE_MEMBER", "INVISIBLE_REFERENCE")

package rxhttp.wrapper.cookie

import okhttp3.Cookie
import okhttp3.HttpUrl
import okhttp3.internal.cache.DiskLruCache
import okio.ByteString.Companion.encodeUtf8
import okio.Source
import okio.buffer
import rxhttp.wrapper.OkHttpCompat
import java.io.File
import java.io.IOException
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap

open class CookieStore(
    private val directory: File?,
    private val maxSize: Long,
    enabledMemory: Boolean,
) : ICookieJar {
    constructor() : this(null, Int.MAX_VALUE.toLong(), true)
    constructor(directory: File?) : this(directory, Int.MAX_VALUE.toLong(), true)
    constructor(directory: File?, enabledMemory: Boolean) : this(directory, Int.MAX_VALUE.toLong(), enabledMemory)

    init {
        require(enabledMemory || directory != null) { "Memory or disk caching must be enabled" }
    }

    private val memoryCache = if (enabledMemory) ConcurrentHashMap<String, ConcurrentHashMap<String, Cookie>>() else null
    private var diskCache: DiskLruCache? = null

    private fun getDiskLruCache(): DiskLruCache? {
        if (directory != null && diskCache == null) {
            diskCache = OkHttpCompat.newDiskLruCache(directory, 1, 1, maxSize)
        }
        return diskCache
    }

    override fun saveCookie(url: HttpUrl, cookie: Cookie) {
        saveCookie(url, arrayListOf(cookie))
    }

    override fun saveCookie(url: HttpUrl, cookies: List<Cookie>) {
        val host = url.host
        val cookieMap = memoryCache?.get(host) ?: ConcurrentHashMap<String, Cookie>().also {
            memoryCache?.put(host, it)
        }
        for (cookie in cookies) cookieMap[getToken(cookie)] = cookie
        val cache = getDiskLruCache() ?: return
        var editor: DiskLruCache.Editor? = null
        try {
            editor = cache.edit(md5(host)) ?: return
            writeCookie(editor, cookieMap)
            editor.commit()
        } catch (e: Exception) {
            e.printStackTrace()
        } finally {
            try {
                editor?.abort()
            } catch (ignored: Exception) {
            }
        }
    }

    override fun loadCookie(url: HttpUrl): List<Cookie> {
        val host = url.host
        memoryCache?.get(host)?.let { return matchCookies(url, it) }
        val cookieMap = ConcurrentHashMap<String, Cookie>()
        val cache = getDiskLruCache()
        if (cache != null) {
            var snapshot: DiskLruCache.Snapshot? = null
            try {
                snapshot = cache[md5(host)] ?: return Collections.emptyList()
                for (cookie in readCookie(url, snapshot.getSource(0))) {
                    cookieMap[getToken(cookie!!)] = cookie
                }
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                OkHttpCompat.closeQuietly(snapshot)
            }
        }
        if (cookieMap.isNotEmpty()) memoryCache?.put(host, cookieMap)
        return matchCookies(url, cookieMap)
    }

    private fun matchCookies(url: HttpUrl, cookies: Map<String, Cookie>): List<Cookie> {
        val matches = cookies.values.filter { it.matches(url) && it.expiresAt > System.currentTimeMillis() }
        return Collections.unmodifiableList(matches)
    }

    private fun getToken(cookie: Cookie) =
        "${cookie.name}; ${cookie.domain}; ${cookie.path}; ${cookie.secure}"

    override fun removeCookie(url: HttpUrl) {
        val host = url.host
        memoryCache?.remove(host)
        val cache = getDiskLruCache() ?: return
        try {
            cache.remove(md5(host))
        } catch (e: IOException) {
            e.printStackTrace()
        }
    }

    override fun removeAllCookie() {
        memoryCache?.clear()
        val cache = getDiskLruCache() ?: return
        try {
            cache.evictAll()
        } catch (e: IOException) {
            e.printStackTrace()
        }
    }

    private fun readCookie(url: HttpUrl, input: Source): List<Cookie?> {
        val cookies = ArrayList<Cookie?>()
        try {
            val source = input.buffer()
            for (i in 0 until source.readInt()) cookies.add(Cookie.parse(url, source.readUtf8LineStrict()))
        } finally {
            input.close()
        }
        return cookies
    }

    private fun writeCookie(editor: DiskLruCache.Editor, cookies: Map<String, Cookie>) {
        val sink = editor.newSink(0).buffer()
        sink.writeInt(cookies.size)
        for (cookie in cookies.values) sink.writeUtf8(cookie.toString()).writeByte(10)
        sink.close()
    }

    private fun md5(key: String) = key.encodeUtf8().md5().hex()
}
