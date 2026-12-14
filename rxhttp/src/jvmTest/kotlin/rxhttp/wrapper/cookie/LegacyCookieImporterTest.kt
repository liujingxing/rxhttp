package rxhttp.wrapper.cookie

import io.ktor.http.Url
import kotlinx.coroutines.test.runTest
import java.io.DataOutputStream
import java.io.File
import java.nio.file.Files
import java.security.MessageDigest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals

/**
 * - Author: liujingxing
 * - Date: 2026-12-11 18:04:21 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
class LegacyCookieImporterTest {
    // 验证旧记录只迁移一次且不能跨域发送。
    @Test
    fun importsCleanCookiesOnceAndPreservesTheirScope() = runTest {
        val directory = Files.createTempDirectory("rxhttp-legacy-test").toFile()
        try {
            val key = MessageDigest.getInstance("MD5").digest("example.test".toByteArray()).toHexString()
            val legacy = File(directory, "$key.0")
            DataOutputStream(legacy.outputStream()).use {
                it.writeInt(3)
                it.write("token=abc; path=/account; secure; httponly\n".toByteArray())
                it.write("shared=def; domain=example.test; path=/\n".toByteArray())
                it.write("expired=yes; expires=Thu, 01 Jan 1970 00:00:00 GMT\n".toByteArray())
            }
            File(directory, "journal").writeText("libcore.io.DiskLruCache\n1\n1\n1\n\nCLEAN $key ${legacy.length()}\n")
            val bytes = legacy.readBytes()
            val store = CookieStore(directory.absolutePath)
            val origin = listOf("https://example.test")
            assertEquals(2, LegacyCookieImporter.importCookies(directory, origin, store))
            val reopened = CookieStore(directory.absolutePath)
            assertEquals(0, LegacyCookieImporter.importCookies(directory, origin, reopened))
            assertEquals(listOf("token", "shared"), reopened.get(Url("https://example.test/account")).map { it.name })
            assertEquals(listOf("shared"), reopened.get(Url("http://example.test/account")).map { it.name })
            assertEquals(listOf("shared"), reopened.get(Url("https://sub.example.test/account")).map { it.name })
            assertEquals(listOf("shared"), reopened.get(Url("https://example.test/accounting")).map { it.name })
            assertContentEquals(bytes, legacy.readBytes())
        } finally {
            directory.deleteRecursively()
        }
    }
}
