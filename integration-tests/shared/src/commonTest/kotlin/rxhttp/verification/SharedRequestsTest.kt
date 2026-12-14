package rxhttp.verification

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.client.plugins.HttpRequestRetry
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.HttpStatement
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import io.ktor.util.AttributeKey
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.io.bytestring.ByteString
import rxhttp.RxHttpPlugins
import rxhttp.wrapper.RequestFactory
import rxhttp.wrapper.coroutines.RequestAwait
import rxhttp.wrapper.coroutines.RequestFlow
import rxhttp.toFlow
import rxhttp.toAwait
import rxhttp.verification.generated.RxHttp
import rxhttp.verification.generated.toFlowText
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals

/**
 * - Author: liujingxing
 * - Date: 2026-12-11 18:04:21 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
class SharedRequestsTest {
    // 验证当前目标可实际调用生成的接口。
    @Test
    fun usesGeneratedApiOnCurrentPlatform() = runTest {
        val client = HttpClient(MockEngine { request ->
            assertEquals("rxhttp.test", request.url.host)
            assertEquals("/items/tea", request.url.encodedPath)
            assertEquals("in stock", request.url.parameters["sort"])
            respond(request.headers["X-Call"] ?: "tea")
        })
        try {
            RxHttpPlugins.init(client)
            val url = buildItemRequest().url.build()
            assertEquals("rxhttp.test", url.host)
            assertEquals("/items/tea", url.encodedPath)
            assertEquals("in stock", url.parameters["sort"])
            assertEquals("tea", awaitItem())
            assertEquals("tea", flowItem())
            val parsed = awaitCustomItem()
            val raw: HttpResponse = parsed.raw()
            assertEquals(HttpStatusCode.OK, raw.status)
            assertEquals("tea", parsed.body())
            val parsedFlow = RxHttp.get("items/tea")
                .addQuery("sort", "in stock")
                .toFlowText<String>()
                .toFlowRxHttpResponse()
                .first()
            assertEquals("tea", parsedFlow.body())
            val factory: RequestFactory = RxHttp.get("items/tea").addQuery("sort", "in stock")
            val awaited: RequestAwait<String> = factory.toAwait()
            val flow: RequestFlow<String> = factory.toFlow()
            assertEquals("tea", awaited.await())
            assertEquals("tea", flow.first())
            val custom = factory.prepareRequest { headers.append("X-Call", "custom") }
            assertEquals("custom", custom.body<String>())
            val statement: HttpStatement = factory.prepareRequest()
            assertEquals("tea", statement.execute { it.bodyAsText() })
            assertEquals("tea", statement.body<String>())
        } finally {
            client.close()
        }
    }

    // 从独立工程调用生成的泛型 setBody，验证请求与响应均经过指定客户端。
    @Test
    fun negotiatesTypedCollections() = runTest {
        val key = AttributeKey<String>("RequestSource")
        val engine = MockEngine { request ->
            assertEquals("shared", request.attributes[key])
            assertEquals("[[1,2]]", request.body.toByteArray().decodeToString())
            respond("[[3,4]]", headers = headersOf(HttpHeaders.ContentType, "application/json"))
        }
        HttpClient(engine) { install(ContentNegotiation) { json() } }.use { client ->
            val result = RxHttp.postBody("https://rxhttp.test/items")
                .setHttpClient(client)
                .attribute(key, "shared")
                .setBody(listOf(listOf(1, 2)))
                .toAwait<List<List<Int>>>()
                .await()
            assertEquals(listOf(listOf(3, 4)), result)
        }
    }

    // 用固定字节模拟解密，验证长度修正、泛型解析和单请求开关。
    @Test
    fun decryptsOnlyOptedInRequests() = runTest {
        val engine = MockEngine {
            respond("cipher", headers = Headers.build {
                append("X-Encrypted", "true")
                append(HttpHeaders.ContentLength, "6")
                append(HttpHeaders.ContentType, "text/plain")
            })
        }
        val plugin = responseDecryption { bytes ->
            assertEquals("cipher", bytes.decodeToString())
            "[7]".encodeToByteArray()
        }
        HttpClient(engine) {
            install(plugin)
            install(ContentNegotiation) { json() }
        }.use { client ->
            val plain = RxHttp.get("items").setHttpClient(client)
            assertEquals("cipher", plain.toAwait<String>().await())
            val encrypted = RxHttp.get("items").setHttpClient(client).attribute(Decrypt, true)
            assertEquals(listOf(7), encrypted.toAwait<List<Int>>().await())
            assertEquals("[7]", encrypted.toAwait<String>().await())
            val disabled = RxHttp.get("items").setHttpClient(client).attribute(Decrypt, true).attribute(Decrypt, null)
            assertEquals("cipher", disabled.toAwait<String>().await())
        }
    }

    // 只重试 GET 的临时服务端错误，POST 不自动重放。
    @Test
    fun usesClientRetryPolicy() = runTest {
        var attempts = 0
        HttpClient(MockEngine {
            attempts++
            // 第二次 GET 成功，其他请求模拟临时不可用。
            if (attempts == 2) respond("ok") else respond("busy", HttpStatusCode.ServiceUnavailable)
        }) {
            install(HttpRequestRetry) {
                retryIf(maxRetries = 1) { request, response ->
                    request.method == HttpMethod.Get && response.status == HttpStatusCode.ServiceUnavailable
                }
                retryOnExceptionIf { _, _ -> false }
                delayMillis { 0 }
            }
        }.use { client ->
            assertEquals("ok", RxHttp.get("items").setHttpClient(client).toAwait<String>().await())
            assertEquals(2, attempts)
            val result = RxHttp.postForm("items").setHttpClient(client).toAwait<String>().toAwaitRxHttpResponse().await()
            assertEquals(503, result.code())
            assertEquals(3, attempts)
        }
    }

    // 检查 ByteString 在传输时保留原字节。
    @Test
    fun sendsByteStringAsBinaryBody() = runTest {
        val payload = byteArrayOf(0, 1, -1)
        HttpClient(MockEngine { request ->
            assertEquals(ContentType.Application.OctetStream, request.body.contentType)
            assertContentEquals(payload, request.body.toByteArray())
            respond("received")
        }).use { client ->
            val result = RxHttp.postBody("https://rxhttp.test/bytes")
                .setHttpClient(client)
                .setBody(ByteString(payload), ContentType.Application.OctetStream)
                .toAwait<String>()
                .await()
            assertEquals("received", result)
        }
    }
}
