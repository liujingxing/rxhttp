package rxhttp.wrapper.http

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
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
import io.ktor.utils.io.ByteWriteChannel
import kotlinx.coroutines.test.runTest
import rxhttp.wrapper.utils.DebugOptions
import rxhttp.wrapper.utils.LogLevel
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame

class RequestLogTest {
    @Test
    fun logsRequestAndResponseWithLegacyFormatAndKeepsTheBodyReadable() = runTest {
        val request = HttpRequestBuilder().apply {
            url("https://example.test/items?q=tea")
            method = HttpMethod.Post
            headers.append("X-Request-Id", "123")
            setBody(TextContent("""{"item":"tea"}""", ContentType.Application.Json))
        }
        val events = mutableListOf<Pair<LogLevel, String>>()
        val logger = RequestLog(request, DebugOptions(enabled = true, indentSpaces = 2)) { level, text ->
            events += level to text
        }
        val responseBody = """{"saved":true}"""
        val responseHeaders = Headers.build {
            append(HttpHeaders.ContentType, ContentType.Application.Json.toString())
        }

        logger.request()
        HttpClient(MockEngine { respond(responseBody, HttpStatusCode.Created, responseHeaders) }).use { client ->
            client.prepareRequest(request).execute { response ->
                assertEquals(responseBody, logger.response(response) { it.bodyAsText() })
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

    @Test
    fun streamingRequestsAreNotReplayedAndLargeResponsePreviewsAreBounded() = runTest {
        var uploaded = false
        val body = object : OutgoingContent.WriteChannelContent() {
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
        val logger = RequestLog(request, DebugOptions(enabled = true)) { _, text -> events += text }
        logger.request()
        assertFalse(uploaded)
        assertContains(events.single(), "streamed body omitted")

        val text = "a".repeat(70_000)
        val headers = Headers.build {
            append(HttpHeaders.ContentType, "text/plain")
        }
        HttpClient(MockEngine { respond(text, headers = headers) }).use { client ->
            client.prepareRequest(request).execute { response ->
                assertEquals(text, logger.response(response) { it.bodyAsText() })
            }
        }
        assertContains(events.last(), "body preview limited")
        assertFalse(events.last().contains(text))
    }

    @Test
    fun passesBinaryResponseThroughWithoutReplacingTheKtorCall() = runTest {
        val request = HttpRequestBuilder().apply { url("https://example.test/file") }
        val logger = RequestLog(request, DebugOptions(enabled = true)) { _, _ -> }
        val headers = Headers.build { append(HttpHeaders.ContentType, "application/octet-stream") }
        HttpClient(MockEngine { respond("bytes", headers = headers) }).use { client ->
            client.prepareRequest(request).execute { response ->
                logger.response(response) {
                    assertSame(response, it)
                    assertEquals("bytes", it.bodyAsText())
                }
            }
        }
    }
}
