package rxhttp

import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import rxhttp.wrapper.callback.FileOutputStreamFactory
import rxhttp.wrapper.entity.*
import rxhttp.wrapper.exception.HttpStatusCodeException
import rxhttp.wrapper.parse.StreamParser
import rxhttp.wrapper.utils.Speeder

/**
 * - Author: liujingxing
 * - Date: 2026-12-14 16:08:26 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
class TransferContractTest {
    @get:Rule val folder = TemporaryFolder()

    // 使用独立响应体，避免不同断言重复消费同一个流。
    private fun response(code: Int) = Response.Builder()
        .request(Request.Builder().url("https://example.org/test").build())
        .protocol(Protocol.HTTP_1_1).code(code).message("test")
        .body("abc".toResponseBody()).build()

    // 未知总长、停滞和已完成必须与正常计时区分。
    @Test
    fun remainingTime() {
        assertEquals(3L, Progress<Unit>(1, 6, 2).calculateRemainingTime())
        assertEquals(-1L, Progress<Unit>(1, -1, 2).calculateRemainingTime())
        assertEquals(-1L, Progress<Unit>(1, 6, 0).calculateRemainingTime())
        assertEquals(0L, Progress<Unit>(6, 6, 0).calculateRemainingTime())
        assertEquals(25, Progress<Unit>(1, 4, 1).progress)
        assertThrows(IllegalArgumentException::class.java) { Progress<Unit>(7, 6, 1).fraction }
        assertThrows(IllegalArgumentException::class.java) { Progress<Unit>(1, -2, 1).fraction }
    }

    // 用可控时间验证首个样本、节流和完成时的强制采样。
    @Test
    fun movingAverage() {
        val meter = Speeder(0, 0)
        assertEquals(100L, meter.updateSpeed(100, 1000))
        assertEquals(100L, meter.updateSpeed(180, 1500))
        assertEquals(130L, meter.updateSpeed(180, 1500, true))
    }

    // 续传只发送后缀，文件末尾合法但范围外的偏移必须失败。
    @Test
    fun uploadOffsets() {
        val file = folder.newFile().apply { writeText("abcdef") }
        val body = FileRequestBody(file, 2, null)
        val sink = Buffer()
        body.writeTo(sink)
        assertEquals(4L, body.contentLength())
        assertEquals("cdef", sink.readUtf8())
        assertEquals(0L, FileRequestBody(file, 6, null).contentLength())
        assertThrows(IllegalArgumentException::class.java) { FileRequestBody(file, -1, null) }
        assertThrows(IllegalArgumentException::class.java) { FileRequestBody(file, 7, null) }
    }

    // 206 追加而 200 覆盖，失败响应不得破坏本地文件。
    @Test
    fun downloadOffsets() {
        val file = folder.newFile().apply { writeText("old") }
        val target = FileOutputStreamFactory(file.path)
        assertEquals(3L, target.offsetSize())
        val parser = StreamParser(target)
        assertEquals(file.path, parser.onParse(response(206)))
        assertEquals("oldabc", file.readText())
        parser.onParse(response(200))
        assertThrows(HttpStatusCodeException::class.java) { parser.onParse(response(404)) }
        assertEquals("abc", file.readText())
    }

    // 响应工厂必须拒绝与状态码矛盾的调用。
    @Test
    fun responseState() {
        response(200).use { raw ->
            assertEquals("ok", OkResponse.success("ok", raw).body())
            assertThrows(IllegalArgumentException::class.java) { OkResponse.error<String>(raw.body, raw) }
        }
        response(400).use { raw ->
            assertSame(raw.body, OkResponse.error<String>(raw.body, raw).errorBody())
            assertThrows(IllegalArgumentException::class.java) { OkResponse.success("ok", raw) }
        }
    }

    // 让链尾直接返回本地响应，核对续传请求头和进度计算使用的偏移一致。
    @Test
    fun rangeAndLogging() {
        val file = folder.newFile().apply { writeText("abc") }
        val upload = UpFile("file", file, "remote.txt", 2L)
        assertEquals(2L, upload.skipSize)
        assertEquals("remote.txt", upload.filename)
        val request = Request.Builder().url("https://example.org/test")
            .tag(rxhttp.wrapper.callback.OutputStreamFactory::class.java, FileOutputStreamFactory(file.path))
            .build()
        val base = okhttp3.OkHttpClient()
        val client = base.newBuilder()
            .addInterceptor(rxhttp.wrapper.intercept.RangeInterceptor())
            .addInterceptor(rxhttp.wrapper.intercept.LogInterceptor(base))
            .addInterceptor { chain -> response(206).newBuilder().request(chain.request()).build() }
            .build()
        client.newCall(request).execute().use {
            assertEquals("bytes=3-", it.request.header("Range"))
            assertEquals(3L, it.request.tag(DownloadOffSize::class.java)!!.offSize)
            assertEquals("abc", it.body.string())
        }
        assertTrue(rxhttp.internal.userAgent.matches(Regex("rxhttp/[0-9].*")))
    }

    // 元数据正文只提供长度，不允许绕过解析器再次读取内容。
    @Test
    fun emptyBody() {
        val metadata = EmptyResponseBody(null, 12)
        assertEquals(12L, metadata.contentLength())
        assertThrows(IllegalStateException::class.java) { metadata.source() }
    }
}
