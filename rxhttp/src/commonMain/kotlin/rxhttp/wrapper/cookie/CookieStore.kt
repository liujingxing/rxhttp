package rxhttp.wrapper.cookie

import io.ktor.client.plugins.cookies.CookiesStorage
import io.ktor.http.Cookie
import io.ktor.http.URLProtocol
import io.ktor.http.Url
import io.ktor.http.encodedPath
import io.ktor.http.parseServerSetCookieHeader
import io.ktor.http.renderSetCookieHeader
import io.ktor.util.date.getTimeMillis
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.io.Buffer
import kotlinx.io.IOException
import kotlinx.io.Sink
import kotlinx.io.Source
import kotlinx.io.buffered
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlinx.io.readString
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

class CookieStore @kotlin.jvm.JvmOverloads constructor(
    directory: String? = null,
    private val maxSize: Long = Int.MAX_VALUE.toLong(),
    private val enabledMemory: Boolean = true,
) : CookiesStorage {
    private val directory = directory?.let { Path(it, "rxhttp-v4", "cookies") }
    private val file = this.directory?.let { Path(it, "cookies.bin") }
    private val mutex = Mutex()
    private var memory: CookieState? = null

    init {
        require(enabledMemory || directory != null) { "Memory or disk caching must be enabled" }
        require(maxSize > 0L) { "maxSize must be positive" }
    }

    constructor(directory: String?, enabledMemory: Boolean) : this(
        directory,
        Int.MAX_VALUE.toLong(),
        enabledMemory,
    )

    override suspend fun get(requestUrl: Url): List<Cookie> = withState { state ->
        val now = getTimeMillis()
        if (state.cookies.entries.removeAll { it.value.isExpired(now) }) persistBestEffort(state)
        state.cookies.values.filter { it.matches(requestUrl) }
            .sortedByDescending { it.path.length }
            .map { it.cookie }
    }

    override suspend fun addCookie(requestUrl: Url, cookie: Cookie) {
        addAll(requestUrl, listOf(cookie))
    }

    suspend fun saveCookie(url: Url, cookie: Cookie) = addCookie(url, cookie)

    suspend fun saveCookie(url: Url, cookies: List<Cookie>) = addAll(url, cookies)

    suspend fun loadCookie(url: Url): List<Cookie> = get(url)

    suspend fun removeCookie(url: Url) = withState { state ->
        if (state.cookies.entries.removeAll { it.value.matchesDomain(url.host) }) persistBestEffort(state)
    }

    suspend fun removeAllCookie() = withState { state ->
        state.cookies.clear()
        persistBestEffort(state)
    }

    override fun close() = Unit

    internal suspend fun importLegacy(url: Url, cookies: List<Cookie>): Int = withState { state ->
        val host = url.host.lowercase()
        if (host in state.importedHosts) return@withState 0
        val updated = CookieState(state.cookies.toMutableMap(), state.importedHosts.toMutableSet())
        var imported = 0
        val now = getTimeMillis()
        for (cookie in cookies) {
            val entry = StoredCookie.create(url, cookie, now) ?: continue
            if (!entry.isExpired(now) && entry.key !in updated.cookies) {
                updated.cookies[entry.key] = entry
                imported++
            }
        }
        updated.importedHosts.add(host)
        persist(updated)
        if (enabledMemory) memory = updated
        imported
    }

    private suspend fun addAll(url: Url, cookies: List<Cookie>) = withState { state ->
        val now = getTimeMillis()
        for (cookie in cookies) {
            val entry = StoredCookie.create(url, cookie, now) ?: continue
            if (entry.isExpired(now)) state.cookies.remove(entry.key)
            else state.cookies[entry.key] = entry
        }
        persistBestEffort(state)
    }

    private suspend fun <T> withState(action: (CookieState) -> T): T = withContext(Dispatchers.IO) {
        mutex.withLock {
            val state = memory ?: readCookieFile()
            if (enabledMemory) memory = state
            action(state)
        }
    }

    private fun readCookieFile(): CookieState {
        val sourcePath = file ?: return CookieState()
        return try {
            if (!SystemFileSystem.exists(sourcePath)) return CookieState()
            SystemFileSystem.source(sourcePath).buffered().use { source ->
                require(source.readInt() == FILE_VERSION)
                val state = CookieState()
                repeat(source.readCount()) { state.importedHosts.add(source.readStringField()) }
                repeat(source.readCount()) {
                    val domain = source.readStringField()
                    val path = source.readStringField()
                    val expiresAt = source.readLong().takeUnless { it == Long.MIN_VALUE }
                    val cookie = parseServerSetCookieHeader(source.readStringField())
                    val stored = StoredCookie(cookie, domain, path, expiresAt)
                    state.cookies[stored.key] = stored
                }
                state
            }
        } catch (_: IOException) {
            CookieState()
        } catch (_: IllegalArgumentException) {
            CookieState()
        } catch (_: NoSuchElementException) {
            CookieState()
        }
    }

    private fun persistBestEffort(state: CookieState) {
        try {
            persist(state)
        } catch (_: IOException) {
            // Cookie I/O errors must not turn a completed HTTP call into a failed request.
        }
    }

    @OptIn(ExperimentalUuidApi::class)
    private fun persist(state: CookieState) {
        val destination = file ?: return
        val directory = checkNotNull(directory)
        val metadata = Buffer().apply {
            writeInt(FILE_VERSION)
            writeInt(state.importedHosts.size)
            state.importedHosts.forEach { writeStringField(it) }
        }
        val entries = Buffer()
        var count = 0
        val now = getTimeMillis()
        for (entry in state.cookies.values.toList().asReversed()) {
            if (entry.isExpired(now) || count == MAX_ENTRIES) continue
            val encoded = Buffer().apply {
                writeStringField(entry.domain)
                writeStringField(entry.path)
                writeLong(entry.expiresAt ?: Long.MIN_VALUE)
                writeStringField(renderSetCookieHeader(entry.cookie))
            }
            if (metadata.size + entries.size + encoded.size + Int.SIZE_BYTES > maxSize) continue
            entries.write(encoded, encoded.size)
            count++
        }
        val temporary = Path(directory, "${Uuid.random()}.tmp")
        SystemFileSystem.createDirectories(directory)
        try {
            SystemFileSystem.sink(temporary).buffered().use { sink ->
                sink.write(metadata, metadata.size)
                sink.writeInt(count)
                sink.write(entries, entries.size)
            }
            SystemFileSystem.atomicMove(temporary, destination)
        } finally {
            try {
                SystemFileSystem.delete(temporary, mustExist = false)
            } catch (_: IOException) {
                // A failed replacement leaves the previous snapshot readable.
            }
        }
    }

    private companion object {
        const val FILE_VERSION = 1
        const val MAX_ENTRIES = 100_000
    }

    private fun Source.readCount(): Int = readInt().also { require(it in 0..MAX_ENTRIES) }
}

private class CookieState(
    val cookies: MutableMap<CookieKey, StoredCookie> = linkedMapOf(),
    val importedHosts: MutableSet<String> = linkedSetOf(),
)

private data class CookieKey(val name: String, val domain: String, val path: String)

private data class StoredCookie(
    val cookie: Cookie,
    val domain: String,
    val path: String,
    val expiresAt: Long?,
) {
    val key get() = CookieKey(cookie.name, domain, path)

    fun isExpired(now: Long): Boolean = expiresAt?.let { it <= now } ?: false

    fun matchesDomain(host: String): Boolean =
        if (cookie.domain == null) host.equals(domain, ignoreCase = true) else domainMatches(host, domain)

    fun matches(url: Url): Boolean {
        val requestPath = url.encodedPath.ifEmpty { "/" }
        return matchesDomain(url.host) &&
            (!cookie.secure || url.protocol == URLProtocol.HTTPS || url.protocol == URLProtocol.WSS) &&
            (requestPath == path || (requestPath.startsWith(path) &&
                (path.endsWith('/') || requestPath.getOrNull(path.length) == '/')))
    }

    companion object {
        fun create(url: Url, cookie: Cookie, now: Long): StoredCookie? {
            if (cookie.name.isBlank()) return null
            val host = url.host.lowercase()
            val domain = cookie.domain?.removePrefix(".")?.lowercase() ?: host
            if (domain.isEmpty() || !domainMatches(host, domain)) return null
            val path = cookie.path?.takeIf { it.startsWith('/') }
                ?: url.encodedPath.substringBeforeLast('/', "").ifEmpty { "/" }
            val expiresAt = cookie.maxAge?.let { now + it * 1000L } ?: cookie.expires?.timestamp
            return StoredCookie(cookie, domain, path, expiresAt)
        }
    }
}

private fun domainMatches(host: String, domain: String): Boolean {
    if (host.equals(domain, ignoreCase = true)) return true
    val ipAddress = ':' in host || host.all { it.isDigit() || it == '.' }
    return !ipAddress && host.endsWith(".$domain", ignoreCase = true)
}

private fun Source.readStringField(): String {
    val size = readInt()
    require(size in 0..1_048_576)
    return readString(size.toLong())
}

private fun Sink.writeStringField(value: String) {
    val bytes = value.encodeToByteArray()
    writeInt(bytes.size)
    write(bytes)
}
