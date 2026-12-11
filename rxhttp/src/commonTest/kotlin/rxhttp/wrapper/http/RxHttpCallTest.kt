package rxhttp.wrapper.http

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsChannel
import io.ktor.client.statement.bodyAsText
import io.ktor.client.statement.request
import io.ktor.http.CacheControl
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.utils.io.ByteChannel
import io.ktor.utils.io.readAvailable
import io.ktor.utils.io.readFully
import io.ktor.utils.io.writeFully
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.single
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import rxhttp.RxHttpPlugins
import rxhttp.toAwait
import rxhttp.toFlow
import rxhttp.wrapper.CallFactory
import rxhttp.wrapper.exception.HttpStatusCodeException
import rxhttp.wrapper.param.Param
import rxhttp.wrapper.parse.Parser
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

class RxHttpCallTest {
    @Test
    fun awaitAndFlowPreserveEncodedArgumentsAndGenericResult() = runTest {
        val engine = MockEngine { request ->
            assertEquals("/users/a%2Fb", request.url.encodedPath)
            assertEquals("a&b=+ c", request.url.parameters["q"])
            assertEquals(listOf("one", "two"), request.url.parameters.getAll("duplicate"))
            assertEquals("no-cache", request.headers[HttpHeaders.CacheControl])
            assertEquals(listOf("test"), request.headers.getAll("X-Source"))
            respond("[1,2,3]")
        }
        HttpClient(engine).use { client ->
            val param = Param.get("https://example.test/users/{name}")
                .addPath("name", "a/b")
                .addQuery("q", "a&b=+ c")
                .addAllQuery("duplicate", listOf("one", "two"))
                .cacheControl(CacheControl.NoCache(visibility = null))
            param.getRequestBuilder().headers.append("X-Source", "test")
            val factory = client.callFactory(param)
            assertEquals(listOf(1, 2, 3), factory.toAwait<List<Int>>().await())
            assertEquals(listOf(1, 2, 3), factory.toFlow<List<Int>>().single())
        }
    }

    @Test
    fun typedAndRawStatusRetainErrorBody() = runTest {
        HttpClient(MockEngine { respond("missing", HttpStatusCode.NotFound) }) { expectSuccess = true }.use { client ->
            val factory = client.callFactory(Param.get("https://example.test/missing"))
            val error = assertFailsWith<HttpStatusCodeException> { factory.toAwait<String>().await() }
            assertEquals(404, error.statusCode)
            assertEquals("missing", error.result)
            val response = factory.toAwait<String>().toAwaitOkResponse().await()
            assertEquals(404, response.code())
            assertEquals("missing", response.raw().bodyAsText())
            assertEquals("missing", response.errorBody()?.decodeToString())
        }
    }

    @Test
    fun notModifiedCanReportContentLengthWithoutABody() = runTest {
        HttpClient(MockEngine {
            respond("", HttpStatusCode.NotModified, headersOf(HttpHeaders.ContentLength, "123"))
        }).use { client ->
            val factory = client.callFactory(Param.get("https://example.test/cached"))
            val error = assertFailsWith<HttpStatusCodeException> { factory.toAwait<String>().await() }
            assertEquals(304, error.statusCode)
            val response = factory.toAwait<String>().toAwaitOkResponse().await()
            assertEquals("123", response.raw().headers[HttpHeaders.ContentLength])
            assertEquals(0, response.errorBody()?.size)
        }
    }

    @Test
    fun typedRawResponseCanBeReadAfterAwait() = runTest {
        HttpClient(MockEngine { respond("native response") }).use { client ->
            val factory = client.callFactory(Param.get("https://example.test/raw"))
            val response: HttpResponse = factory.toAwait<HttpResponse>().await()
            assertEquals("native response", response.bodyAsText())
            assertEquals("native response", response.bodyAsText())
        }
    }

    @Test
    fun parserReadsTheFirstByteBeforeTheResponseBodyFinishes() = runTest {
        val unfinishedBody = ByteChannel(autoFlush = true)
        unfinishedBody.writeFully(byteArrayOf(42))
        try {
            HttpClient(MockEngine {
                respond(unfinishedBody, headers = headersOf("X-Result", "ready"))
            }).use { client ->
                val factory = client.callFactory(Param.get("https://example.test/headers"))
                val parser = Parser { response: HttpResponse ->
                    assertFalse(unfinishedBody.isClosedForWrite)
                    val prefix = ByteArray(1)
                    response.bodyAsChannel().readFully(prefix)
                    assertEquals(42.toByte(), prefix[0])
                    response.headers["X-Result"]
                }
                val result = withContext(Dispatchers.Default) {
                    withTimeout(5_000) { factory.toAwait(parser).await() }
                }
                assertEquals("ready", result)
                assertTrue(unfinishedBody.isClosedForWrite)
            }
        } finally {
            unfinishedBody.cancel(null)
        }
    }

    @Test
    fun newCallStreamsWithTheInjectedClientAndCanOnlyExecuteOnce() = runTest {
        HttpClient(MockEngine { request ->
            assertEquals("/missing", request.url.encodedPath)
            respond("missing", HttpStatusCode.NotFound)
        }) { expectSuccess = true }.use { client ->
            val tag = Any()
            val call: RxHttpCall = client.callFactory(Param.get("https://example.test/missing").tag(tag)).newCall()
            call.useResponse { response ->
                assertSame(tag, response.request.tag())
                assertEquals(HttpStatusCode.NotFound, response.status)
                val bytes = ByteArray("missing".length)
                response.bodyAsChannel().readFully(bytes)
                assertEquals("missing", bytes.decodeToString())
            }
            assertFailsWith<IllegalStateException> {
                call.useResponse { it.bodyAsText() }
            }
        }
    }

    @Test
    fun manuallyCanceledCallDoesNotReachTheEngine() = runTest {
        HttpClient(MockEngine { error("A canceled call reached the engine") }).use { client ->
            val call = client.callFactory(Param.get("https://example.test/slow")).newCall()
            call.cancel()
            assertFailsWith<CancellationException> { call.useResponse { it.bodyAsText() } }
        }
    }

    @Test
    fun cancelByTagCancelsAwaitFlowAndExplicitStreaming() = runTest {
        val enteredEngine = Channel<Unit>(capacity = 3)
        val readingResponse = CompletableDeferred<Unit>()
        val unfinishedBody = ByteChannel()
        HttpClient(MockEngine { request ->
            enteredEngine.send(Unit)
            if (request.url.encodedPath == "/stream") respond(unfinishedBody) else awaitCancellation()
        }).use { client ->
            val tag = Any()
            val factory = client.callFactory(Param.get("https://example.test/slow").tag(tag))
            val awaiting = async { factory.toAwait<String>().await() }
            val collecting = async { factory.toFlow<String>().single() }
            val streaming = async {
                client.callFactory(Param.get("https://example.test/stream").tag(tag)).newCall().useResponse {
                    val channel = it.bodyAsChannel()
                    readingResponse.complete(Unit)
                    channel.readAvailable(ByteArray(1))
                }
            }
            repeat(3) { enteredEngine.receive() }
            readingResponse.await()
            RxHttpPlugins.cancelAll(tag)
            assertFailsWith<CancellationException> { awaiting.await() }
            assertFailsWith<CancellationException> { collecting.await() }
            assertFailsWith<CancellationException> { streaming.await() }
        }
    }

    private fun HttpClient.callFactory(param: Param<*>): CallFactory = CallFactory {
        RxHttpPlugins.newCall(param.buildRequest(), this)
    }
}
