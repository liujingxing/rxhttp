package com.example.httpsender

import com.example.httpsender.entity.*
import com.example.httpsender.kt.errorCode
import com.example.httpsender.kt.errorMsg
import com.example.httpsender.parser.ResponseParser
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.get
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import java.net.SocketTimeoutException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import rxhttp.wrapper.exception.ParseException
import rxhttp.wrapper.param.RxHttp
import rxhttp.wrapper.param.RxSimpleHttp

/**
 * - Author: liujingxing
 * - Date: 2026-12-14 16:11:01 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
class SampleContractTest {
    private val url = "https://example.org/"

    // 用 Ktor 内存引擎验证无 data 的消息兜底，以及业务错误保留的请求上下文。
    @Test
    fun businessResponses() = runBlocking {
        var json = """{"errorCode":0,"errorMsg":"ok"}"""
        HttpClient(MockEngine { respond(json, headers = headersOf(HttpHeaders.ContentType, "application/json")) }) {
            install(ContentNegotiation) { json() }
        }.use { client ->
            val parser = ResponseParser.create<String>()
            assertEquals("ok", parser.onParse(client.get(url)))
            json = """{"errorCode":17,"errorMsg":"bad"}"""
            val error = runCatching { parser.onParse(client.get(url)) }.exceptionOrNull() as ParseException
            assertEquals(17, (error as Throwable).errorCode)
            assertEquals("bad", error.errorMsg)
            assertEquals(url, error.url)
            // 验证 Kotlin 序列化对嵌套泛型的还原和错误数据的回退。
            val pages = ResponseParser.create<PageList<Article>>()
            json = """{"errorCode":0,"data":{"datas":[{"id":7}]}}"""
            assertEquals(7, pages.onParse(client.get(url)).datas!!.single().id)
            json = """{"errorCode":17,"errorMsg":"bad","data":""}"""
            val failure = runCatching { pages.onParse(client.get(url)) }.exceptionOrNull()
            assertTrue(failure.toString(), failure is ParseException)
            assertEquals("17", (failure as ParseException).errorCode)
        }
    }

    // 验证示例中动态 JSON 的嵌套模型可由默认 Kotlin 序列化器编码。
    @Test
    fun dynamicJsonModels() = runBlocking {
        HttpClient(MockEngine { request -> respond(request.body.toByteArray()) }) {
            install(ContentNegotiation) { json() }
        }.use { client ->
            val statement = RxHttp.postJson(url).setHttpClient(client)
                .setAssemblyEnabled(false)
                .add("position", Location(114.0, 22.5))
                .add("names", listOf(Name("tea")))
                .prepareRequest()
            assertEquals("""{"position":{"longitude":114.0,"latitude":22.5},"names":[{"name":"tea"}]}""",
                statement.body<String>())
        }
    }

    // 分页内容按文章编号判等，下载任务按 URL 判等。
    @Test
    fun modelIdentity() {
        val page = PageList<Article>().apply {
            curPage = 2
            datas = listOf(Article().apply { id = 7; title = "title" })
        }
        val result = checkNotNull(Response(data = page).data)
        assertEquals(2, result.curPage)
        assertEquals(Article().apply { id = 7 }, result.datas.orEmpty().single())
        assertNotEquals(Article().apply { id = 8 }, result.datas.orEmpty().single())
        assertEquals(DownloadTask(url), DownloadTask(url).apply { state = 2 })
        assertNotEquals(DownloadTask(url), DownloadTask(url + "other"))
        assertEquals("new", Name("old").apply { name = "new" }.name)
        assertEquals(22.5, Location(114.0, 22.5).latitude, 0.0)
        assertSame(User.get(), User.get())
    }

    // 生成入口应保留参数类型、链式返回和普通返回值。
    @Test
    fun generatedFactories() {
        // 生成的专用入口应复用指定的 Ktor 客户端。
        assertSame(RxHttpManager.simpleClient, RxSimpleHttp.get(url).httpClient)
        val form = RxHttp.postEncryptForm(url)
        assertSame(form, form.test1("x").test2(3, 1f))
        assertEquals(5, form.add(2, 3))
        assertEquals(HttpMethod.Post, RxHttp.postEncryptJson(url).param.method)
        assertEquals(HttpMethod.Post, RxHttp.postEncryptJson1(url).param.method)
        assertEquals(url, RxHttp.getEncrypt(url).param.url)
        assertSame(form, form.setSimpleClient())
    }

    // 错误适配保留原始异常，超时和非数字业务码分别按约定兜底。
    @Test
    fun errors() {
        val cause = IllegalStateException("bad")
        val info = ErrorInfo(cause)
        assertSame(cause, info.throwable)
        assertEquals("bad", info.errorMsg)
        assertEquals(-1, cause.errorCode)
        assertTrue(SocketTimeoutException().errorMsg.contains("超时"))
        val failure: Throwable = ParseException("invalid", null)
        assertEquals(-1, failure.errorCode)
        assertEquals("invalid", failure.errorMsg)
    }
}
