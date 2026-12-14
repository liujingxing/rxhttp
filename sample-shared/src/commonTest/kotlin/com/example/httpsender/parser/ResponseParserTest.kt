package com.example.httpsender.parser

import com.example.httpsender.entity.Article
import com.example.httpsender.entity.PageList
import com.example.httpsender.shared.generated.RxHttp
import com.example.httpsender.shared.generated.toAwaitResponse
import com.example.httpsender.shared.generated.toFlowResponse
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.serialization.ContentConvertException
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.flow.single
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import rxhttp.wrapper.exception.HttpStatusCodeException
import rxhttp.wrapper.exception.ParseException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull

/**
 * - Author: liujingxing
 * - Date: 2026-12-14 14:04:41 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
class ResponseParserTest {
    // 对照两种生成入口的分页反序列化结果。
    @Test
    fun generatedAwaitAndFlowDecodeGenericData() = runTest {
        val body = """{"errorCode":0,"data":{"curPage":2,"total":null,"datas":[{"id":7,"title":"Shared API","extra":"ignored"}]}}"""
        client(body).use { client ->
            val await = request(client).toAwaitResponse<PageList<Article>>().await()
            val flow = request(client).toFlowResponse<PageList<Article>>().single()
            for (page in listOf(await, flow)) {
                assertEquals(2, page.curPage)
                assertEquals(0, page.total)
                val article = assertNotNull(page.datas).single()
                assertEquals(7, article.id)
                assertEquals("Shared API", article.title)
            }
        }
    }

    // 确认错误数据结构不会掩盖业务失败。
    @Test
    fun businessErrorIsReportedBeforeDecodingData() = runTest {
        client("""{"errorCode":-1,"errorMsg":"Session expired","data":"unexpected payload"}""").use { client ->
            val error = assertFailsWith<ParseException> {
                request(client).toAwaitResponse<PageList<Article>>().await()
            }
            assertEquals("-1", error.errorCode)
            assertEquals("Session expired", error.message)
            assertEquals(HttpStatusCode.OK, error.response?.status)
        }
    }

    // 业务成功时保留客户端的类型错误。
    @Test
    fun invalidSuccessDataKeepsConversionError() = runTest {
        client("""{"errorCode":0,"data":"unexpected payload"}""").use { client ->
            assertFailsWith<ContentConvertException> {
                request(client).toAwaitResponse<Article>().await()
            }
        }
    }

    // 验证字符串结果的空数据回退规则。
    @Test
    fun emptyDataFallsBackToMessageForString() = runTest {
        client("""{"errorMsg":"Saved","data":null}""").use { client ->
            assertEquals("Saved", request(client).toAwaitResponse<String>().await())
            val error = assertFailsWith<ParseException> {
                request(client).toAwaitResponse<Article>().await()
            }
            assertEquals("0", error.errorCode)
            assertEquals("Saved", error.message)
        }
    }

    // 验证非成功状态优先于 JSON 解析。
    @Test
    fun httpFailureIsReportedBeforeDecodingJson() = runTest {
        client("Service unavailable", HttpStatusCode.ServiceUnavailable).use { client ->
            val error = assertFailsWith<HttpStatusCodeException> {
                request(client).toAwaitResponse<String>().await()
            }
            assertEquals(503, error.statusCode)
            assertEquals("Service unavailable", error.result)
        }
    }

    // 提供固定状态和正文的模拟客户端。
    private fun client(body: String, status: HttpStatusCode = HttpStatusCode.OK): HttpClient =
        HttpClient(MockEngine { respond(body, status, headersOf(HttpHeaders.ContentType, "application/json")) }) {
            install(ContentNegotiation) {
                json(Json {
                    ignoreUnknownKeys = true
                    coerceInputValues = true
                })
            }
        }

    // 为文章请求注入隔离的测试客户端。
    private fun request(client: HttpClient) = RxHttp.get("https://example.test/articles").setHttpClient(client)

}
