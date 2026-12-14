package rxhttp

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.utils.io.ByteChannel
import io.ktor.utils.io.readFully
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import rxhttp.wrapper.RequestFactory
import rxhttp.wrapper.http.toHttpStatement
import rxhttp.wrapper.entity.FileRequestBody
import rxhttp.wrapper.entity.Progress
import rxhttp.wrapper.entity.ProgressReporter
import rxhttp.wrapper.exception.HttpStatusCodeException
import rxhttp.wrapper.param.Param

/**
 * - Author: liujingxing
 * - Date: 2026-12-14 16:08:26 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
class TransferContractTest {
    @get:Rule val folder = TemporaryFolder()

    // 对未知长度、无速度和已完成状态分别处理，正数秒数向上取整。
    @Test
    fun remainingTime() {
        assertEquals(-1L, Progress<Unit>(3, -1, 5).calculateRemainingTime())
        assertEquals(-1L, Progress<Unit>(3, 10, 0).calculateRemainingTime())
        assertEquals(0L, Progress<Unit>(11, 10, 0).calculateRemainingTime())
        assertEquals(2L, Progress<Unit>(3, 10, 5).calculateRemainingTime())
        assertEquals(100, Progress<Unit>(11, 10, 1).progress)
    }

    // 即使没有达到最小上报间隔，完成事件也必须送达。
    @Test
    fun progressThrottle() = runBlocking {
        val events = mutableListOf<Long>()
        val reporter = ProgressReporter(60000) { current, _, _ -> events.add(current) }
        reporter.report(1, 3)
        reporter.report(2, 3)
        reporter.report(3, 3)
        assertEquals(listOf(1L, 3L), events)
    }

    // 续传跳过前缀，拒绝负偏移和超过文件长度的偏移。
    @Test
    fun uploadOffsets() = runBlocking {
        val file = folder.newFile().apply { writeText("abcdef") }
        val channel = ByteChannel(autoFlush = true)
        val body = FileRequestBody(file, 2, null)
        body.writeTo(channel)
        val bytes = ByteArray(4)
        channel.readFully(bytes)
        assertEquals("cdef", bytes.decodeToString())
        assertEquals(4L, body.contentLength)
        assertEquals(0L, FileRequestBody(file, 6, null).contentLength)
        assertTrue(runCatching { FileRequestBody(file, -1, null).writeTo(channel) }.exceptionOrNull() is IllegalArgumentException)
        assertTrue(runCatching { FileRequestBody(file, 9, null).writeTo(channel) }.isFailure)
    }

    // 以实际文件长度构造 Range，部分响应追加，完整响应覆盖，失败不破坏文件。
    @Test
    fun downloadOffsets() = runBlocking {
        val file = folder.newFile().apply { writeText("abc") }
        var calls = 0
        HttpClient(MockEngine { request ->
            assertEquals("bytes=${file.length()}-", request.headers[HttpHeaders.Range])
            // 三次请求依次模拟服务端支持续传、忽略续传和拒绝资源。
            when (++calls) {
                1 -> respond("def", HttpStatusCode.PartialContent, headersOf(HttpHeaders.ContentRange, "bytes 3-5/6"))
                2 -> respond("new")
                else -> respond("bad", HttpStatusCode.NotFound)
            }
        }).use { client ->
            val request = Param.get("https://example.test/file").buildRequest()
            val task = RequestFactory { request.toHttpStatement(client, it) }.toDownloadAwait(file.path, append = true)
            task.await()
            assertEquals("abcdef", file.readText())
            task.await()
            assertEquals("new", file.readText())
            assertTrue(task.awaitResult().exceptionOrNull() is HttpStatusCodeException)
            assertEquals("new", file.readText())
        }
    }

    // 续传按本地已有字节和实际落盘进度报告，不把服务器返回的分段当成整份文件。
    @Test
    fun resumedFlowIncludesExistingBytes() = runBlocking {
        val file = folder.newFile().apply { writeText("abc") }
        HttpClient(MockEngine {
            assertEquals("bytes=3-", it.headers[HttpHeaders.Range])
            respond("def", HttpStatusCode.PartialContent, headersOf(HttpHeaders.ContentRange, "bytes 3-5/6"))
        }).use { client ->
            val request = Param.get("https://example.test/file").buildRequest()
            val factory = RequestFactory { request.toHttpStatement(client, it) }
            val events = factory.toDownloadFlow(file.path, append = true).toFlowProgress().toList()
            assertEquals(listOf(3L, 6L), events.filterNot { it.isResult }.map { it.currentSize })
            assertEquals(file.canonicalPath, events.last().result)
            assertEquals("abcdef", file.readText())
            assertNull(request.headers[HttpHeaders.Range])
        }
    }

    // 空响应和错误响应分别保留状态、空值和原始错误字节。
    @Test
    fun responseState() = runBlocking {
        HttpClient(MockEngine { respond("denied", HttpStatusCode.Forbidden) }).use { client ->
            val request = Param.get("https://example.test/").buildRequest()
            val response = RequestFactory { request.toHttpStatement(client, it) }
                .toAwaitString().toAwaitRxHttpResponse().await()
            assertFalse(response.isSuccessful())
            assertNull(response.body())
            assertEquals(403, response.code())
            assertEquals("denied", response.errorBody()!!.decodeToString())
        }
    }
}
