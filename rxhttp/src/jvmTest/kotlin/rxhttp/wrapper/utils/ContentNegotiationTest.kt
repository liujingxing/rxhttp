package rxhttp.wrapper.utils

import com.google.gson.FieldNamingPolicy
import io.ktor.client.HttpClient
import io.ktor.client.call.NoTransformationFoundException
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.serialization.gson.gson
import kotlinx.coroutines.test.runTest
import rxhttp.internal.configureRxHttp
import rxhttp.toAwait
import rxhttp.wrapper.RequestFactory
import rxhttp.wrapper.http.toHttpStatement
import rxhttp.wrapper.exception.HttpStatusCodeException
import rxhttp.wrapper.param.Param
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/**
 * - Author: liujingxing
 * - Date: 2026-12-14 14:04:41 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
class ContentNegotiationTest {
    private val url = "https://example.test/items"
    private val json = headersOf(HttpHeaders.ContentType, "application/json")
    private data class Item(val itemId: Int)

    // 使用调用方的命名策略发送对象，并根据完整泛型类型接收集合。
    @Test
    fun customClientOwnsBothDirections() = runTest {
        val engine = MockEngine { request ->
            assertEquals("""[{"item_id":42}]""", request.body.toByteArray().decodeToString())
            respond("""[{"item_id":73}]""", headers = json)
        }
        HttpClient(engine) {
            install(ContentNegotiation) { gson { setFieldNamingPolicy(FieldNamingPolicy.LOWER_CASE_WITH_UNDERSCORES) } }
        }.use { client ->
            val request = Param.postBody(url).setBody(listOf(Item(42))).buildRequest()
            val factory = RequestFactory { request.toHttpStatement(client, it) }
            assertEquals(listOf(Item(73)), factory.toAwait<List<Item>>().await())
        }
    }

    // 在引擎边界检查异构字段、原始 JSON 数字和数组的实际编码。
    @Test
    fun dynamicJsonPreservesPrecisionAndNestedValues() = runTest {
        val engine = MockEngine { request -> respond(request.body.toByteArray()) }
        HttpClient(engine) { configureRxHttp() }.use { client ->
            val obj = Param.postJson(url).addJsonElement("x", "9223372036854775808")
                .add("k", listOf("a\nb", true)).add("item", mapOf("itemId" to 3))
            val array = Param.postJsonArray(url).add("a").add(null).addJsonElement("""{"id":2}""")
            val first = obj.buildRequest().toHttpStatement(client).execute { it.bodyAsText() }
            val second = array.buildRequest().toHttpStatement(client).execute { it.bodyAsText() }
            assertEquals("""{"x":9223372036854775808,"k":["a\nb",true],"item":{"itemId":3}}""", first)
            assertEquals("""["a",null,{"id":2}]""", second)
        }
    }

    // 明确传入未启用内容协商的客户端时，不使用默认客户端兜底。
    @Test
    fun customClientRequiresItsOwnPlugin() = runTest {
        HttpClient(MockEngine { respond("[1]", headers = json) }).use { client ->
            val factory = RequestFactory { Param.get(url).buildRequest().toHttpStatement(client, it) }
            assertFailsWith<NoTransformationFoundException> { factory.toAwait<List<Int>>().await() }
            assertEquals("[1]", factory.toAwait<String>().await())
        }
    }

    // 验证 HTTP 失败优先于内容协商且保留原始错误。
    @Test
    fun rejectsUnsuccessfulStatusAndRetainsErrorBody() = runTest {
        HttpClient(MockEngine { respond("missing", HttpStatusCode.NotFound) }).use { client ->
            val factory = RequestFactory { Param.get(url).buildRequest().toHttpStatement(client, it) }
            val error = assertFailsWith<HttpStatusCodeException> { factory.toAwait<List<Int>>().await() }
            assertEquals(404, error.statusCode)
            assertEquals("missing", error.result)
            assertEquals("missing", error.response.bodyAsText())
        }
    }
}
