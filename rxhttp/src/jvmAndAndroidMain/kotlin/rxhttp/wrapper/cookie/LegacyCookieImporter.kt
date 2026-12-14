package rxhttp.wrapper.cookie

import io.ktor.http.Cookie
import io.ktor.http.URLProtocol
import io.ktor.http.Url
import io.ktor.http.parseServerSetCookieHeader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.DataInputStream
import java.io.File
import java.io.IOException
import java.security.MessageDigest

/**
 * - Author: liujingxing
 * - Date: 2026-12-11 18:04:21 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
object LegacyCookieImporter {
    /**
     * Imports clean RxHttp 3.x cookie entries for [origins]. Each origin can be a base URL or a hostname.
     * Call this before requests start and while no 3.x instance is writing to the old directory.
     */
    suspend fun importCookies(directory: File, origins: Iterable<String>, destination: CookieStore): Int {
        val groups = withContext(Dispatchers.IO) {
            val byKey = origins.map { origin ->
                // 缺少协议的旧记录按 HTTPS 地址解析。
                Url(if ("://" in origin) origin else "https://$origin").also { url ->
                    require(url.host.isNotBlank() && url.protocol in listOf(URLProtocol.HTTP, URLProtocol.HTTPS)) {
                        "Invalid legacy cookie origin: $origin"
                    }
                }
            }.associateBy { md5(it.host.lowercase()) }
            val lengths = readJournal(directory, byKey.keys)
            lengths.mapNotNull { (key, length) ->
                readCookies(File(directory, "$key.0"), length)?.let { byKey.getValue(key) to it }
            }
        }
        var imported = 0
        for ((url, cookies) in groups) imported += destination.importLegacy(url, cookies)
        return imported
    }

    // 从旧日志中恢复已提交文件的长度。
    private fun readJournal(directory: File, keys: Set<String>): Map<String, Long> {
        val journal = File(directory, "journal").takeIf(File::isFile)
            ?: File(directory, "journal.bkp").takeIf(File::isFile)
            // 缺少日志时跳过迁移。
            ?: return emptyMap()
        return journal.bufferedReader().use { reader ->
            val magic = reader.readLine()
            val version = reader.readLine()
            val appVersion = reader.readLine()
            val slots = reader.readLine()
            val blank = reader.readLine()
            // 未知日志格式不可按旧布局读取。
            if (magic != "libcore.io.DiskLruCache" || version != "1" || appVersion != "1" ||
                slots != "1" || blank != ""
            ) {
                return@use emptyMap()
            }
            val cleanLengths = mutableMapOf<String, Long>()
            reader.forEachLine { line ->
                val parts = line.split(' ', limit = 3)
                val key = parts.getOrNull(1)
                // 只处理允许迁移的主机键。
                if (key != null && key in keys) {
                    // 根据日志操作重建最终有效记录。
                    when (parts.first()) {
                        "CLEAN" -> {
                            val size = parts.getOrNull(2)?.toLongOrNull()
                            // 有效文件至少包含数量字段。
                            if (size != null && size >= Int.SIZE_BYTES) cleanLengths[key] = size
                            else cleanLengths.remove(key)
                        }
                        "REMOVE", "DIRTY" -> cleanLengths.remove(key)
                    }
                }
            }
            cleanLengths
        }
    }

    // 校验旧文件完整性后逐条解析 Cookie。
    private fun readCookies(file: File, length: Long): List<Cookie>? {
        // 未写完或长度变化的文件不可迁移。
        if (!file.isFile || file.length() != length) return null
        return try {
            DataInputStream(file.inputStream().buffered()).use { input ->
                val count = input.readInt()
                // 限制条目数，防止损坏记录触发超量读取。
                if (count < 0 || count > 100_000 || count > length - Int.SIZE_BYTES) return null
                val reader = input.bufferedReader(Charsets.UTF_8)
                buildList {
                    repeat(count) {
                        // 提前结束表示整条记录不完整。
                        val line = reader.readLine() ?: return null
                        val cookie = runCatching { parseServerSetCookieHeader(line) }.getOrNull()
                        // 忽略无法解析的旧 Cookie。
                        if (cookie != null) add(cookie)
                    }
                }
            }
        } catch (_: IOException) {
            null
        }
    }

    // 沿用旧存储以主机摘要定位文件的规则。
    private fun md5(host: String): String =
        MessageDigest.getInstance("MD5").digest(host.toByteArray(Charsets.UTF_8)).toHexString()
}
