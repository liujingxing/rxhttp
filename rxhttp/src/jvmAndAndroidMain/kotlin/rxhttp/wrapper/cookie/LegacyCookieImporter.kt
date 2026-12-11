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

object LegacyCookieImporter {
    /**
     * Imports clean RxHttp 3.x cookie entries for [origins]. Each origin can be a base URL or a hostname.
     * Call this before requests start and while no 3.x instance is writing to the old directory.
     */
    suspend fun importCookies(directory: File, origins: Iterable<String>, destination: CookieStore): Int {
        val groups = withContext(Dispatchers.IO) {
            val byKey = origins.map { origin ->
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

    private fun readJournal(directory: File, keys: Set<String>): Map<String, Long> {
        val journal = File(directory, "journal").takeIf(File::isFile)
            ?: File(directory, "journal.bkp").takeIf(File::isFile)
            ?: return emptyMap()
        return journal.bufferedReader().use { reader ->
            val magic = reader.readLine()
            val version = reader.readLine()
            val appVersion = reader.readLine()
            val slots = reader.readLine()
            val blank = reader.readLine()
            if (magic != "libcore.io.DiskLruCache" || version != "1" || appVersion != "1" ||
                slots != "1" || blank != ""
            ) {
                return@use emptyMap()
            }
            val cleanLengths = mutableMapOf<String, Long>()
            reader.forEachLine { line ->
                val parts = line.split(' ', limit = 3)
                val key = parts.getOrNull(1)
                if (key != null && key in keys) {
                    when (parts.first()) {
                        "CLEAN" -> {
                            val size = parts.getOrNull(2)?.toLongOrNull()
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

    private fun readCookies(file: File, length: Long): List<Cookie>? {
        if (!file.isFile || file.length() != length) return null
        return try {
            DataInputStream(file.inputStream().buffered()).use { input ->
                val count = input.readInt()
                if (count < 0 || count > 100_000 || count > length - Int.SIZE_BYTES) return null
                val reader = input.bufferedReader(Charsets.UTF_8)
                buildList {
                    repeat(count) {
                        val line = reader.readLine() ?: return null
                        val cookie = runCatching { parseServerSetCookieHeader(line) }.getOrNull()
                        if (cookie != null) add(cookie)
                    }
                }
            }
        } catch (_: IOException) {
            null
        }
    }

    private fun md5(host: String): String =
        MessageDigest.getInstance("MD5").digest(host.toByteArray(Charsets.UTF_8)).toHexString()
}
