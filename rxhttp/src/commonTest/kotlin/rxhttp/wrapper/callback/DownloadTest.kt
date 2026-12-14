package rxhttp.wrapper.callback

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.prepareGet
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException
import kotlinx.io.buffered
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlinx.io.files.SystemTemporaryDirectory
import kotlinx.io.readString
import kotlinx.io.writeString
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

/**
 * - Author: liujingxing
 * - Date: 2026-12-11 18:04:21 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
class DownloadTest {
    // 验证区间匹配才追加，完整响应从头覆盖。
    @OptIn(ExperimentalUuidApi::class)
    @Test
    fun appendRequiresAMatchingPartialResponseAnd200ReplacesTheFile() = runTest {
        val path = Path(SystemTemporaryDirectory, "rxhttp-test-${Uuid.random()}")
        val factory = FileOutputStreamFactory(path.toString())
        // 用指定响应和本地偏移模拟下载。
        suspend fun transfer(status: HttpStatusCode, body: String, range: String?, offset: Long) {
            val headers = Headers.build {
                append(HttpHeaders.ContentLength, body.length.toString())
                // 仅分段测试提供区间响应头。
                if (range != null) append(HttpHeaders.ContentRange, range)
            }
            HttpClient(MockEngine { respond(body, status, headers) }).use { client ->
                client.prepareGet("https://example.test/file").execute {
                    download(it, factory, offset)
                }
            }
        }
        // 读回临时文件确认实际写入结果。
        fun content() = SystemFileSystem.source(path).buffered().use { it.readString() }
        try {
            SystemFileSystem.sink(path).buffered().use { it.writeString("abc") }
            assertFailsWith<IOException> {
                transfer(HttpStatusCode.PartialContent, "zz", "bytes 2-3/4", 3L)
            }
            assertEquals("abc", content())
            transfer(HttpStatusCode.PartialContent, "de", "bytes 3-4/5", 3L)
            assertEquals("abcde", content())
            transfer(HttpStatusCode.OK, "new", null, 5L)
            assertEquals("new", content())
        } finally {
            SystemFileSystem.delete(path, mustExist = false)
        }
    }
}
