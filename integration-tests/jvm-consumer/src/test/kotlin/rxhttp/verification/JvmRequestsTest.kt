package rxhttp.verification

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.HttpHeaders
import io.ktor.http.content.OutgoingContent
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.flow.single
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test
import rxhttp.wrapper.param.RxHttp
import rxhttp.wrapper.param.toAwaitOrigin
import rxhttp.wrapper.param.toAwaitTyped
import rxhttp.wrapper.param.toFlowOrigin
import rxhttp.wrapper.param.toFlowTyped

/**
 * - Author: liujingxing
 * - Date: 2026-12-14 18:34:55 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
class JvmRequestsTest {
    // 使用 JVM 生成的 Await 和 Flow 解析包含空元素的嵌套列表。
    @Test
    fun parsesNestedTypes() = runBlocking {
        val engine = MockEngine {
            respond("[[1,null]]", headers = headersOf(HttpHeaders.ContentType, "application/json"))
        }
        HttpClient(engine) { install(ContentNegotiation) { json() } }.use { client ->
            val request = RxHttp.get("items").setHttpClient(client)
            val expected = listOf(listOf(1, null))
            assertEquals(expected, request.toAwaitTyped<List<List<Int?>>>().await())
            assertEquals(expected, request.toFlowTyped<List<List<Int?>>>().single())
        }
    }

    // 工厂优先于相同签名的构造方法，有额外业务参数时仍调用相应构造方法。
    @Test
    fun selectsFactoryAndKeepsOverloads() = runBlocking {
        HttpClient(MockEngine { respond("ok") }).use { client ->
            val request = RxHttp.get("items").setHttpClient(client)
            assertEquals("factory", request.toAwaitOrigin<List<Int?>>().await())
            assertEquals("factory", request.toFlowOrigin<List<Int?>>().single())
            assertEquals("extra", request.toAwaitOrigin<List<Int?>>("extra").await())
            assertEquals("extra", request.toFlowOrigin<List<Int?>>("extra").single())
        }
    }

    // 对象和数组重载均直接接受 Kotlin JSON 节点。
    @Test
    fun buildsJsonRequests() {
        val item = buildJsonObject { put("id", 1) }
        val items = buildJsonArray { add(item) }
        assertEquals(item, RxHttp.postJson("items").addAll(item).buildRequest().body)
        assertEquals(items, RxHttp.postJsonArray("items").addAll(items).buildRequest().body)
    }

    // 通过 KSP 生成的 JVM 入口验证域名选择、编码和请求头。
    @Test
    fun buildsRequestsWithGeneratedDomains() {
        val request = JvmRequests.buildDefaultRequest()
        assertEquals("GET", request.method.value)
        assertEquals("https://rxhttp.test/items/tea?sort=in%20stock", request.url.buildString())
        assertEquals("application/json", request.headers["Accept"])
        assertEquals("https://mirror.rxhttp.test/items/tea", JvmRequests.buildMirrorRequest().url.buildString())
    }

    // 二进制请求必须保留零字节和非 ASCII 字节。
    @Test
    fun buildsByteStringAsBinaryBody() {
        val payload = byteArrayOf(0, 1, -1)
        val request = JvmRequests.buildBinaryRequest(payload)
        assertEquals("POST", request.method.value)
        assertArrayEquals(payload, (request.body as OutgoingContent.ByteArrayContent).bytes())
    }
}
