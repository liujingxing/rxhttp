package rxhttp.wrapper.http

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.client.plugins.ClientRequestException
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.HttpTimeoutCapability
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.get
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.HttpStatement
import io.ktor.client.statement.bodyAsChannel
import io.ktor.client.statement.bodyAsText
import io.ktor.http.CacheControl
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import io.ktor.utils.io.ByteChannel
import io.ktor.utils.io.readAvailable
import io.ktor.utils.io.readFully
import io.ktor.utils.io.writeFully
import kotlin.reflect.typeOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.single
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import rxhttp.internal.configureRxHttp
import rxhttp.toAwait
import rxhttp.toFlow
import rxhttp.wrapper.RequestFactory
import rxhttp.wrapper.cache.CacheMode
import rxhttp.wrapper.entity.RxHttpResponse
import rxhttp.wrapper.exception.HttpStatusCodeException
import rxhttp.wrapper.param.Param
import rxhttp.wrapper.parse.Parser
import rxhttp.wrapper.parse.SmartParser

/**
 * - Author: liujingxing
 * - Date: 2026-12-11 18:04:21 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
class HttpStatementTest {
    // 自定义解析器可复用父类的正文读取和 HTTP 状态检查。
    @Test
    fun extendsSmartParser() = runTest {
        val parser = object : SmartParser<String>(typeOf<String>()) {
            // 使用默认文本解析后再处理业务格式。
            override suspend fun onParse(response: HttpResponse): String = super.onParse(response).trim()
        }
        HttpClient(MockEngine { request ->
            // 同一个解析器应在非成功响应上抛出状态异常。
            if (request.url.encodedPath == "/ok") respond("  ok  ")
            else respond("missing", HttpStatusCode.NotFound)
        }).use { client ->
            val success = client.requestFactory(Param.get("https://example.test/ok"))
            assertEquals("ok", success.toAwait(parser).await())
            val failure = client.requestFactory(Param.get("https://example.test/missing"))
            assertFailsWith<HttpStatusCodeException> { failure.toFlow(parser).single() }
        }
    }

    // 验证内置客户端的超时、Cookie 隔离、状态处理和 Kotlin JSON 双向转换。
    @Test
    fun defaultClientConfiguration() = runTest {
        val url = "https://example.test/defaults"
        val engine = MockEngine { request ->
            val timeout = assertNotNull(request.getCapabilityOrNull(HttpTimeoutCapability))
            assertEquals(10_000L, timeout.connectTimeoutMillis)
            assertEquals(10_000L, timeout.socketTimeoutMillis)
            assertEquals(null, timeout.requestTimeoutMillis)
            assertEquals(null, request.headers[HttpHeaders.Cookie])
            // 首次响应设置 Cookie，后续请求不得自动回传。
            if (request.url.encodedPath == "/login") {
                respond("missing", HttpStatusCode.NotFound, headersOf(HttpHeaders.SetCookie, "id=1; Path=/"))
            } else {
                assertEquals("[[1,2]]", request.body.toByteArray().decodeToString())
                respond("[[3,4]]", headers = headersOf(HttpHeaders.ContentType, "application/json"))
            }
        }
        HttpClient(engine) { configureRxHttp() }.use { client ->
            assertEquals(HttpStatusCode.NotFound, client.get("https://example.test/login").status)
            val factory = client.requestFactory(Param.postBody(url).setBody(listOf(listOf(1, 2))))
            assertEquals(listOf(listOf(3, 4)), factory.toAwait<List<List<Int>>>().await())
        }
    }

    // 对照两种调用方式的参数转义和泛型结果。
    @Test
    fun awaitAndFlowPreserveEncodedArgumentsAndGenericResult() = runTest {
        val engine = MockEngine { request ->
            assertEquals("/users/a%2Fb", request.url.encodedPath)
            assertEquals("a&b=+ c", request.url.parameters["q"])
            assertEquals(listOf("one", "two"), request.url.parameters.getAll("duplicate"))
            assertEquals("no-cache", request.headers[HttpHeaders.CacheControl])
            assertEquals(listOf("test"), request.headers.getAll("X-Source"))
            respond("[1,2,3]", headers = headersOf(HttpHeaders.ContentType, "application/json"))
        }
        HttpClient(engine) { install(ContentNegotiation) { json() } }.use { client ->
            val param = Param.get("https://example.test/users/{name}")
                .addPath("name", "a/b")
                .addQuery("q", "a&b=+ c")
                .addAllQuery("duplicate", listOf("one", "two"))
                .cacheControl(CacheControl.NoCache(visibility = null))
            param.getRequestBuilder().headers.append("X-Source", "test")
            val factory = client.requestFactory(param)
            assertEquals(listOf(1, 2, 3), factory.toAwait<List<Int>>().await())
            assertEquals(listOf(1, 2, 3), factory.toFlow<List<Int>>().single())
        }
    }

    // 同时设置三项超时后，后续修改和清零不能影响已经构建的请求。
    @Test
    fun requestTimeoutsAreIndependent() {
        val param = Param.get("https://example.test").setReadTimeoutMillis(200)
            .setRequestTimeoutMillis(300).setConnectTimeoutMillis(100)
        val first = param.buildRequest()
        param.setReadTimeoutMillis(0).setConnectTimeoutMillis(0).setRequestTimeoutMillis(0)
        assertEquals(RequestTimeouts(), param.buildRequest().requestOptions.timeouts)
        assertEquals(RequestTimeouts(100, 200, 300), first.requestOptions.timeouts)
        assertFailsWith<IllegalArgumentException> { param.setReadTimeoutMillis(-1) }
    }

    // 各平台均将连接超时交给 Ktor，具体支持情况由引擎决定。
    @Test
    fun forwardsConnectTimeoutToEngine() = runTest {
        val engine = MockEngine { request ->
            val config = assertNotNull(request.getCapabilityOrNull(HttpTimeoutCapability))
            assertEquals(1500L, config.connectTimeoutMillis)
            assertEquals(10_000L, config.socketTimeoutMillis)
            respond("ok")
        }
        HttpClient(engine) { configureRxHttp() }.use { client ->
            val builder = Param.get("https://example.test").setConnectTimeoutMillis(1500).buildRequest()
            builder.toHttpStatement(client).execute { assertEquals("ok", it.bodyAsText()) }
        }
    }

    // 单项覆盖不影响客户端提供的其他超时。
    @Test
    fun requestInheritsClientTimeouts() = runTest {
        val builder = Param.get("https://example.test").setReadTimeoutMillis(3500).buildRequest()
        for (deadline in listOf(8000L, 9000L)) {
            HttpClient(MockEngine { request ->
                val config = assertNotNull(request.getCapabilityOrNull(HttpTimeoutCapability))
                assertEquals(3500L, config.socketTimeoutMillis)
                assertEquals(deadline, config.requestTimeoutMillis)
                respond("ok")
            }) {
                install(HttpTimeout) {
                    socketTimeoutMillis = 2000
                    requestTimeoutMillis = deadline
                }
            }.use { client ->
                builder.toHttpStatement(client).execute { assertEquals("ok", it.bodyAsText()) }
            }
        }
    }

    // 未安装 HttpTimeout 的客户端也应限制业务解析的总时长。
    @Test
    fun requestDeadlineIncludesParsing() = runTest {
        val engine = MockEngine.create {
            dispatcher = StandardTestDispatcher(testScheduler)
            addHandler { respond("ok") }
        }
        HttpClient(engine).use { client ->
            val param = Param.get("https://example.test").setRequestTimeoutMillis(5000)
            var parsing = false
            assertFailsWith<TimeoutCancellationException> {
                client.requestFactory(param).toAwait(Parser<Unit> {
                    parsing = true
                    awaitCancellation()
                }).await()
            }
            assertTrue(parsing)
        }
    }

    // 验证状态异常和包装结果都保留错误正文。
    @Test
    fun typedAndRawStatusRetainErrorBody() = runTest {
        HttpClient(MockEngine { respond("missing", HttpStatusCode.NotFound) }) { expectSuccess = true }.use { client ->
            val factory = client.requestFactory(Param.get("https://example.test/missing"))
            val error = assertFailsWith<HttpStatusCodeException> { factory.toAwait<String>().await() }
            assertEquals(404, error.statusCode)
            assertEquals("missing", error.result)
            assertFailsWith<HttpStatusCodeException>("Response envelopes require explicit wrapping") {
                factory.toAwait<RxHttpResponse<String>>().await()
            }
            val response = factory.toAwait<String>().toAwaitRxHttpResponse().await()
            assertEquals(404, response.code())
            assertEquals("missing", response.raw().bodyAsText())
            assertEquals("missing", response.errorBody()?.decodeToString())
        }
    }

    // 验证声明长度的 304 不会触发正文读取。
    @Test
    fun notModifiedCanReportContentLengthWithoutABody() = runTest {
        HttpClient(MockEngine {
            respond("", HttpStatusCode.NotModified, headersOf(HttpHeaders.ContentLength, "123"))
        }).use { client ->
            val factory = client.requestFactory(Param.get("https://example.test/cached"))
            val error = assertFailsWith<HttpStatusCodeException> { factory.toAwait<String>().await() }
            assertEquals(304, error.statusCode)
            val response = factory.toFlow<String>().toFlowRxHttpResponse().single()
            assertEquals("123", response.raw().headers[HttpHeaders.ContentLength])
            assertEquals(0, response.errorBody()?.size)
        }
    }

    // 检查保存的原始响应在返回后仍可读取。
    @Test
    fun typedRawResponseCanBeReadAfterAwait() = runTest {
        HttpClient(MockEngine { respond("native response") }).use { client ->
            val factory = client.requestFactory(Param.get("https://example.test/raw"))
            val response: HttpResponse = factory.toAwait<HttpResponse>().await()
            assertEquals("native response", response.bodyAsText())
            assertEquals("native response", response.bodyAsText())
        }
    }

    // 确认解析器无需等待完整响应才开始读取。
    @Test
    fun parserReadsTheFirstByteBeforeTheResponseBodyFinishes() = runTest {
        val unfinishedBody = ByteChannel(autoFlush = true)
        unfinishedBody.writeFully(byteArrayOf(42))
        try {
            HttpClient(MockEngine {
                respond(unfinishedBody, headers = headersOf("X-Result", "ready"))
            }).use { client ->
                val factory = client.requestFactory(Param.get("https://example.test/headers"))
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

    // 验证客户端注入、流式读取和重复执行。
    @Test
    fun prepareRequestReturnsReusableStatement() = runTest {
        HttpClient(MockEngine { request ->
            assertEquals("/missing", request.url.encodedPath)
            respond("missing", HttpStatusCode.NotFound)
        }) { expectSuccess = true }.use { client ->
            val statement: HttpStatement = client.requestFactory(Param.get("https://example.test/missing")).prepareRequest()
            statement.execute { response ->
                assertEquals(HttpStatusCode.NotFound, response.status)
                val bytes = ByteArray("missing".length)
                response.bodyAsChannel().readFully(bytes)
                assertEquals("missing", bytes.decodeToString())
            }
            assertEquals("missing", statement.body<String>())
            assertEquals("missing", statement.execute().bodyAsText())
            // 共享客户端的原生请求仍使用自己的状态校验。
            assertFailsWith<ClientRequestException> { client.get("https://example.test/missing") }
        }
    }

    // 取消同一请求的一次执行，不影响并发的另一次执行。
    @Test
    fun concurrentExecutionsAreIndependent() = runTest {
        val entered = Channel<Unit>(2)
        val release = CompletableDeferred<Unit>()
        HttpClient(MockEngine {
            entered.send(Unit)
            release.await()
            respond("ok")
        }).use { client ->
            val statement = client.requestFactory(Param.get("https://example.test")).prepareRequest()
            val first = async { statement.body<String>() }
            val second = async { statement.body<String>() }
            repeat(2) { entered.receive() }
            first.cancel()
            release.complete(Unit)
            assertFailsWith<CancellationException> { first.await() }
            assertEquals("ok", second.await())
        }
    }

    // 协程取消也要覆盖读取正文之后的业务解析。
    @Test
    fun cancelJobDuringParsing() = runTest {
        val parsed = CompletableDeferred<Unit>()
        HttpClient(MockEngine { respond("ok") }).use { client ->
            val factory = client.requestFactory(Param.get("https://example.test"))
            val result = async {
                factory.toAwait(Parser<Unit> {
                    assertEquals("ok", it.bodyAsText())
                    parsed.complete(Unit)
                    awaitCancellation()
                }).await()
            }
            parsed.await()
            result.cancel()
            assertFailsWith<CancellationException> { result.await() }
        }
    }

    // 每次修改都应只影响当前语句，同一语句重复上传仍会发出最终进度。
    @Test
    fun configureStatementAndRepeatUpload() = runTest {
        val bytes = "payload".encodeToByteArray()
        val progress = mutableListOf<Long>()
        val request = Param.postBody("https://example.test/upload")
            .setBody(bytes)
            .setProgressCallback(500) { current, _, _ -> progress += current }
            .buildRequest()
        HttpClient(MockEngine {
            assertTrue(it.body.toByteArray().contentEquals(bytes))
            respond(it.headers["X-Call"] ?: "default")
        }).use { client ->
            val factory = RequestFactory { request.toHttpStatement(client, it) }
            val first = factory.prepareRequest { headers.append("X-Call", "first") }
            repeat(2) { assertEquals("first", first.body<String>()) }
            assertEquals("default", factory.prepareRequest().body<String>())
            assertEquals(listOf(7L, 7L, 7L), progress)
        }
    }

    // 普通 GET 通过 Ktor 读取响应进度，结果在进度之后交付。
    @Test
    fun responseProgressPrecedesResult() = runTest {
        HttpClient(MockEngine { respond("hello", headers = headersOf(HttpHeaders.ContentLength, "5")) }).use { client ->
            val factory = client.requestFactory(Param.get("https://example.test/download"))
            val events = factory.toFlow<String>().toFlowProgress().toList()
            assertEquals(5L, events.first().currentSize)
            assertEquals(5L, events.first().totalSize)
            assertEquals("hello", events.last().result)
        }
    }

    // 缺少缓存插件的自建客户端不能将仅缓存请求降级成网络请求。
    @Test
    fun cacheRequiresPluginOnlyWhenEnabled() = runTest {
        HttpClient(MockEngine { error("unexpected network access") }).use { client ->
            val param = Param.get("https://example.test").setCacheMode(CacheMode.ONLY_CACHE)
            val failure = assertFailsWith<IllegalStateException> { client.requestFactory(param).prepareRequest() }
            assertTrue(failure.message.orEmpty().contains("RxHttpCache"))
        }
    }

    // 检查执行前取消不会触发实际传输。
    @Test
    fun manuallyCanceledCallDoesNotReachTheEngine() = runTest {
        HttpClient(MockEngine { error("A canceled call reached the engine") }).use { client ->
            val statement = client.requestFactory(Param.get("https://example.test/slow")).prepareRequest()
            val job = async(start = CoroutineStart.LAZY) { statement.body<String>() }
            job.cancel()
            assertFailsWith<CancellationException> { job.await() }
        }
    }

    // 检查父任务取消覆盖等待、收集和直接消费三条路径。
    @Test
    fun parentCancellationStopsAwaitFlowAndExplicitStreaming() = runTest {
        val enteredEngine = Channel<Unit>(capacity = 3)
        val readingResponse = CompletableDeferred<Unit>()
        val unfinishedBody = ByteChannel()
        HttpClient(MockEngine { request ->
            enteredEngine.send(Unit)
            // 流式端点保持通道开放以验证取消。
            if (request.url.encodedPath == "/stream") respond(unfinishedBody) else awaitCancellation()
        }).use { client ->
            val factory = client.requestFactory(Param.get("https://example.test/slow"))
            val group = Job(coroutineContext[Job])
            val scope = CoroutineScope(coroutineContext + group)
            val awaiting = scope.async { factory.toAwait<String>().await() }
            val collecting = scope.async { factory.toFlow<String>().single() }
            val streaming = scope.async {
                client.requestFactory(Param.get("https://example.test/stream")).prepareRequest().execute {
                    val channel = it.bodyAsChannel()
                    readingResponse.complete(Unit)
                    channel.readAvailable(ByteArray(1))
                }
            }
            repeat(3) { enteredEngine.receive() }
            readingResponse.await()
            group.cancel()
            assertFailsWith<CancellationException> { awaiting.await() }
            assertFailsWith<CancellationException> { collecting.await() }
            assertFailsWith<CancellationException> { streaming.await() }
        }
    }

    // 将模拟客户端绑定到单次请求工厂。
    private fun HttpClient.requestFactory(param: Param<*>): RequestFactory = RequestFactory {
        param.buildRequest().toHttpStatement(this, it)
    }
}
