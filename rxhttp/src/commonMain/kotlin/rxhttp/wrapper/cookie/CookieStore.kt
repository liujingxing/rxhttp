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

/**
 * - Author: liujingxing
 * - Date: 2026-12-11 18:04:21 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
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

    // 筛选当前地址可发送的有效 Cookie。
    override suspend fun get(requestUrl: Url): List<Cookie> = withState { state ->
        val now = getTimeMillis()
        // 清理过期项后同步更新持久化状态。
        if (state.cookies.entries.removeAll { it.value.isExpired(now) }) persistBestEffort(state)
        state.cookies.values.filter { it.matches(requestUrl) }
            .sortedByDescending { it.path.length }
            .map { it.cookie }
    }

    // 保存响应设置的 Cookie 并校验来源。
    override suspend fun addCookie(requestUrl: Url, cookie: Cookie) {
        addAll(requestUrl, listOf(cookie))
    }

    // 按来源地址保存会话记录。
    suspend fun saveCookie(url: Url, cookie: Cookie) = addCookie(url, cookie)

    // 按来源地址保存会话记录。
    suspend fun saveCookie(url: Url, cookies: List<Cookie>) = addAll(url, cookies)

    // 读取与请求地址和有效期匹配的记录。
    suspend fun loadCookie(url: Url): List<Cookie> = get(url)

    // 移除指定范围内的会话记录。
    suspend fun removeCookie(url: Url) = withState { state ->
        // 删除命中记录后才需要写回。
        if (state.cookies.entries.removeAll { it.value.matchesDomain(url.host) }) persistBestEffort(state)
    }

    // 清空已保存的会话记录。
    suspend fun removeAllCookie() = withState { state ->
        state.cookies.clear()
        persistBestEffort(state)
    }

    // 存储操作已独立关闭文件，无需额外清理。
    override fun close() = Unit

    // 按主机迁移旧记录并保留已有的新值。
    internal suspend fun importLegacy(url: Url, cookies: List<Cookie>): Int = withState { state ->
        val host = url.host.lowercase()
        // 同一主机只迁移一次。
        if (host in state.importedHosts) return@withState 0
        val updated = CookieState(state.cookies.toMutableMap(), state.importedHosts.toMutableSet())
        var imported = 0
        val now = getTimeMillis()
        for (cookie in cookies) {
            val entry = StoredCookie.create(url, cookie, now) ?: continue
            // 只导入未过期且未被新记录覆盖的条目。
            if (!entry.isExpired(now) && entry.key !in updated.cookies) {
                updated.cookies[entry.key] = entry
                imported++
            }
        }
        updated.importedHosts.add(host)
        persist(updated)
        // 成功持久化后才替换可选内存快照。
        if (enabledMemory) memory = updated
        imported
    }

    // 批量合并输入中的有效字段。
    private suspend fun addAll(url: Url, cookies: List<Cookie>) = withState { state ->
        val now = getTimeMillis()
        for (cookie in cookies) {
            val entry = StoredCookie.create(url, cookie, now) ?: continue
            // 过期的同键 Cookie 表示删除。
            if (entry.isExpired(now)) state.cookies.remove(entry.key)
            else state.cookies[entry.key] = entry
        }
        persistBestEffort(state)
    }

    // 串行访问内存或磁盘中的会话状态。
    private suspend fun <T> withState(action: (CookieState) -> T): T = withContext(Dispatchers.IO) {
        mutex.withLock {
            val state = memory ?: readCookieFile()
            // 仅在启用内存缓存时保留状态。
            if (enabledMemory) memory = state
            action(state)
        }
    }

    // 从持久化快照恢复 Cookie 和迁移标记。
    private fun readCookieFile(): CookieState {
        // 未指定文件时从空状态开始。
        val sourcePath = file ?: return CookieState()
        return try {
            // 首次运行尚无磁盘记录。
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

    // 尝试保存快照，隔离存储故障。
    private fun persistBestEffort(state: CookieState) {
        try {
            persist(state)
        } catch (_: IOException) {
            // Cookie I/O errors must not turn a completed HTTP call into a failed request.
        }
    }

    // 在容量限制内写入有效记录。
    @OptIn(ExperimentalUuidApi::class)
    private fun persist(state: CookieState) {
        // 纯内存配置不执行磁盘写入。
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
            // 排除过期项并限制条目数量。
            if (entry.isExpired(now) || count == MAX_ENTRIES) continue
            val encoded = Buffer().apply {
                writeStringField(entry.domain)
                writeStringField(entry.path)
                writeLong(entry.expiresAt ?: Long.MIN_VALUE)
                writeStringField(renderSetCookieHeader(entry.cookie))
            }
            // 写入前检查整个文件的容量上限。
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

    // 校验记录数量后再分配读取空间。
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

    // 比较当前时间与记录有效期限。
    fun isExpired(now: Long): Boolean = expiresAt?.let { it <= now } ?: false

    // 按主机限定或域名规则匹配地址。
    fun matchesDomain(host: String): Boolean =
        // 没有 Domain 属性的 Cookie 只允许精确主机。
        if (cookie.domain == null) host.equals(domain, ignoreCase = true) else domainMatches(host, domain)

    // 检查记录是否适用于当前请求。
    fun matches(url: Url): Boolean {
        val requestPath = url.encodedPath.ifEmpty { "/" }
        return matchesDomain(url.host) &&
            (!cookie.secure || url.protocol == URLProtocol.HTTPS || url.protocol == URLProtocol.WSS) &&
            (requestPath == path || (requestPath.startsWith(path) &&
                (path.endsWith('/') || requestPath.getOrNull(path.length) == '/')))
    }

    companion object {
        // 校验来源主机并规范化 Cookie 作用域。
        fun create(url: Url, cookie: Cookie, now: Long): StoredCookie? {
            // 拒绝无法标识的记录。
            if (cookie.name.isBlank()) return null
            val host = url.host.lowercase()
            val domain = cookie.domain?.removePrefix(".")?.lowercase() ?: host
            // 拒绝越域设置 Cookie。
            if (domain.isEmpty() || !domainMatches(host, domain)) return null
            val path = cookie.path?.takeIf { it.startsWith('/') }
                ?: url.encodedPath.substringBeforeLast('/', "").ifEmpty { "/" }
            val expiresAt = cookie.maxAge?.let { now + it * 1000L } ?: cookie.expires?.timestamp
            return StoredCookie(cookie, domain, path, expiresAt)
        }
    }
}

// 校验域名相同或符合子域边界。
private fun domainMatches(host: String, domain: String): Boolean {
    // 主机完全相同时无需检查子域。
    if (host.equals(domain, ignoreCase = true)) return true
    val ipAddress = ':' in host || host.all { it.isDigit() || it == '.' }
    return !ipAddress && host.endsWith(".$domain", ignoreCase = true)
}

// 按长度前缀读取字符串并检查边界。
private fun Source.readStringField(): String {
    val size = readInt()
    require(size in 0..1_048_576)
    return readString(size.toLong())
}

// 写入字符串的字节长度及内容。
private fun Sink.writeStringField(value: String) {
    val bytes = value.encodeToByteArray()
    writeInt(bytes.size)
    write(bytes)
}
