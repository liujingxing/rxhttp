package rxhttp.wrapper.http

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.logging.Logger
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.prepareRequest
import io.ktor.client.request.setBody
import io.ktor.client.request.url
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.OutgoingContent
import io.ktor.http.content.TextContent
import io.ktor.serialization.kotlinx.json.json
import io.ktor.utils.io.ByteWriteChannel
import kotlinx.coroutines.test.runTest
import rxhttp.wrapper.param.Param
import rxhttp.wrapper.utils.DebugOptions
import rxhttp.wrapper.utils.LogLevel
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame

/**
 * - Author: liujingxing
 * - Date: 2026-12-11 18:04:21 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
class RequestLogTest {
    // 只检查状态时，日志不能等待大正文被消费。
    @Test
    fun loggingAllowsEarlyReturn() = runTest {
        val events = mutableListOf<String>()
        val request = Param.get("https://example.test/large").buildRequest()
        val logger = RequestLog(request, DebugOptions()) { _, message -> events += message }
        val headers = Headers.build { append(HttpHeaders.ContentType, "text/plain") }
        HttpClient(MockEngine { respond("x".repeat(1_000_000), headers = headers) }).use { client ->
            client.prepareRequest(request).execute { response ->
                assertEquals(HttpStatusCode.OK, logger.observe(response).status)
            }
        }
        assertContains(events.last(), "response closed before EOF")
    }

    // 通过发送管线记录序列化后的 JSON，同时隐藏请求和响应中的凭证。
    @Test
    fun pluginLogsSerializedBodyAndMasksCredentials() = runTest {
        val events = mutableListOf<String>()
        val engine = MockEngine {
            respond("ok", headers = Headers.build { append(HttpHeaders.SetCookie, "token=response-secret") })
        }
        HttpClient(engine) {
            install(ContentNegotiation) { json() }
            install(RxHttpLogging) {
                logger = object : Logger {
                    // 收集插件的最终输出。
                    override fun log(message: String) {
                        events += message
                    }
                }
            }
        }.use { client ->
            val request = Param.postBody("https://example.test/items").setBody(mapOf("id" to 17))
                .addHeader("authorization", "Bearer request-secret").buildRequest()
            request.toHttpStatement(client).execute { assertEquals("ok", it.bodyAsText()) }
        }
        assertEquals(2, events.size)
        assertContains(events.first(), """{"id":17}""")
        assertContains(events.last(), "request end")
        assertFalse(events.any { "secret" in it })
    }

    // 接收器连回退消息也无法输出时，调用方仍应正常返回。
    @Test
    fun failingLogSinkDoesNotInterruptRequest() {
        val request = HttpRequestBuilder().apply { url("https://example.test/items") }
        var attempts = 0
        val logger = RequestLog(request, DebugOptions()) { _, _ ->
            attempts++
            error("Log sink unavailable")
        }
        logger.request()
        assertEquals(2, attempts)
    }

    // 检查日志格式及记录后的正文可读性。
    @Test
    fun logsRequestAndResponseWithLegacyFormatAndKeepsTheBodyReadable() = runTest {
        val request = HttpRequestBuilder().apply {
            url("https://example.test/items?q=tea")
            method = HttpMethod.Post
            headers.append("X-Request-Id", "123")
            setBody(TextContent("""{"item":"tea"}""", ContentType.Application.Json))
        }
        val events = mutableListOf<Pair<LogLevel, String>>()
        val logger = RequestLog(request, DebugOptions(indentSpaces = 2)) { level, text ->
            events += level to text
        }
        val responseBody = """{"saved":true}"""
        val responseHeaders = Headers.build {
            append(HttpHeaders.ContentType, ContentType.Application.Json.toString())
        }

        logger.request()
        HttpClient(MockEngine { respond(responseBody, HttpStatusCode.Created, responseHeaders) }).use { client ->
            client.prepareRequest(request).execute { response ->
                assertEquals(responseBody, logger.observe(response).bodyAsText())
            }
        }
        logger.failure(IllegalStateException("example"))

        assertEquals(listOf(LogLevel.DEBUG, LogLevel.INFO, LogLevel.ERROR), events.map { it.first })
        assertContains(events[0].second, "request start ------>")
        assertContains(events[0].second, "POST https://example.test/items?q=tea")
        assertContains(events[0].second, "X-Request-Id: 123")
        assertContains(events[0].second, "\n  \"item\": \"tea\"")
        assertContains(events[1].second, "request end ------>")
        assertContains(events[1].second, "HTTP/1.1 201 Created ")
        assertContains(events[1].second, "\n  \"saved\": true")
        assertContains(events[2].second, "IllegalStateException: example")
    }

    // 验证流式上传不重放且长响应预览受限。
    @Test
    fun streamingRequestsAreNotReplayedAndLargeResponsePreviewsAreBounded() = runTest {
        var uploaded = false
        val body = object : OutgoingContent.WriteChannelContent() {
            // 将请求体内容写入发送通道。
            override suspend fun writeTo(channel: ByteWriteChannel) {
                uploaded = true
            }
        }
        val request = HttpRequestBuilder().apply {
            url("https://example.test/stream")
            method = HttpMethod.Post
            setBody(body)
        }
        val events = mutableListOf<String>()
        val logger = RequestLog(request, DebugOptions()) { _, text -> events += text }
        logger.request()
        assertFalse(uploaded)
        assertContains(events.single(), "streamed body omitted")

        val text = "a".repeat(70_000)
        val headers = Headers.build {
            append(HttpHeaders.ContentType, "text/plain")
        }
        HttpClient(MockEngine { respond(text, headers = headers) }).use { client ->
            client.prepareRequest(request).execute { response ->
                assertEquals(text, logger.observe(response).bodyAsText())
            }
        }
        assertContains(events.last(), "body preview limited")
        assertFalse(events.last().contains(text))
    }

    // 确认二进制预览不替换底层调用。
    @Test
    fun passesBinaryResponseThroughWithoutReplacingTheKtorCall() = runTest {
        val request = HttpRequestBuilder().apply { url("https://example.test/file") }
        val logger = RequestLog(request, DebugOptions()) { _, _ -> }
        val headers = Headers.build { append(HttpHeaders.ContentType, "application/octet-stream") }
        HttpClient(MockEngine { respond("bytes", headers = headers) }).use { client ->
            client.prepareRequest(request).execute { response ->
                logger.observe(response).let {
                    assertSame(response, it)
                    assertEquals("bytes", it.bodyAsText())
                }
            }
        }
    }
}
