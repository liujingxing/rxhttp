package com.example.httpsender

import com.example.httpsender.entity.*
import com.example.httpsender.interceptor.RedirectInterceptor
import com.example.httpsender.interceptor.TokenInterceptor
import com.example.httpsender.kt.errorCode
import com.example.httpsender.kt.errorMsg
import com.example.httpsender.parser.ResponseParser
import com.example.httpsender.parser.java.DoubleTypeParser
import com.example.httpsender.parser.java.ResponseParser as JavaParser
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.ResponseBody.Companion.toResponseBody
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.*
import org.junit.Test
import rxhttp.wrapper.callback.IConverter
import rxhttp.wrapper.converter.GsonConverter
import rxhttp.wrapper.exception.ParseException
import rxhttp.wrapper.exception.ProxyException
import rxhttp.wrapper.param.Method
import rxhttp.wrapper.param.RxHttp
import rxhttp.wrapper.param.RxSimpleHttp
import java.net.SocketTimeoutException

/**
 * - Author: liujingxing
 * - Date: 2026-12-14 16:11:01 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
class SampleContractTest {
    private val url = "https://example.org/"

    // 使用带转换器的真实请求标签构造独立响应。
    private fun response(json: String) = okhttp3.Response.Builder()
        .request(Request.Builder().url(url).tag(IConverter::class.java, GsonConverter.create()).build())
        .protocol(Protocol.HTTP_1_1).code(200).message("ok").body(json.toResponseBody()).build()

    // 两种实现必须兼容无 data 的字符串消息，并保留非零业务码。
    @Test
    fun businessResponses() {
        val success = """{"errorCode":0,"errorMsg":"ok"}"""
        val failure = """{"errorCode":17,"errorMsg":"bad"}"""
        listOf(ResponseParser<String>(String::class.java), JavaParser<String>(String::class.java)).forEach {
            assertEquals("ok", it.onParse(response(success)))
            val error = assertThrows(ParseException::class.java) { it.onParse(response(failure)) }
            assertEquals(17, (error as Throwable).errorCode)
            assertEquals("bad", error.errorMsg)
            assertEquals(url, error.requestUrl)
        }
        val pair = DoubleTypeParser<String, String>(String::class.java, String::class.java)
        assertThrows(ParseException::class.java) { pair.onParse(response(failure)) }
    }

    // 分页内容按文章编号判等，下载任务按 URL 判等。
    @Test
    fun modelIdentity() {
        val page = PageList<Article>().apply {
            curPage = 2
            setDatas(arrayListOf(Article().apply { id = 7; title = "title" }))
        }
        val result = Response<PageList<Article>>().apply { data = page }
        assertEquals(2, result.data.curPage)
        assertEquals(Article().apply { id = 7 }, result.data.datas.single())
        assertNotEquals(Article().apply { id = 8 }, result.data.datas.single())
        assertEquals(DownloadTask(url), DownloadTask(url).apply { state = 2 })
        assertNotEquals(DownloadTask(url), DownloadTask(url + "other"))
        assertEquals("new", Name("old").apply { name = "new" }.name)
        assertEquals(22.5, Location(114.0, 22.5).latitude, 0.0)
        assertSame(User.get(), User.get())
    }

    // 生成入口应保留参数类型、链式返回和普通返回值。
    @Test
    fun generatedFactories() {
        // 调试拦截器可能复制客户端，但专属连接池必须继续复用。
        assertSame(RxHttpManager.simpleClient.connectionPool, RxSimpleHttp.get(url).okHttpClient.connectionPool)
        val form = RxHttp.postEncryptForm(url)
        assertSame(form, form.test1("x").test2(3, 1f))
        assertEquals(5, form.add(2, 3))
        assertEquals(Method.POST, RxHttp.postEncryptJson(url).param.method)
        assertEquals(Method.POST, RxHttp.postEncryptJson1(url).param.method)
        assertEquals(url, RxHttp.getEncrypt(url).param.url)
        assertSame(form, form.setSimpleClient().setXmlConverter().setFastJsonConverter())
    }

    // 禁用客户端自动跳转，确保由示例拦截器处理 308，正常响应不重复刷新凭证。
    @Test
    fun redirectOnce() {
        MockWebServer().use { server ->
            server.enqueue(MockResponse().setResponseCode(308).addHeader("Location", server.url("/new")))
            server.enqueue(MockResponse().setBody("ok"))
            val client = OkHttpClient.Builder().followRedirects(false)
                .addInterceptor(TokenInterceptor()).addInterceptor(RedirectInterceptor()).build()
            client.newCall(Request.Builder().url(server.url("/old")).build()).execute().use {
                assertEquals("ok", it.body.string())
                assertEquals("/new", it.request.url.encodedPath)
            }
            assertEquals(2, server.requestCount)
        }
    }

    // 错误适配不能丢失原始异常，代理异常保留请求上下文。
    @Test
    fun errors() {
        val cause = IllegalStateException("bad")
        var info: ErrorInfo? = null
        OnError { info = it }.accept(cause)
        assertSame(cause, info!!.throwable)
        assertEquals("bad", info.errorMsg)
        assertEquals(-1, cause.errorCode)
        assertTrue(SocketTimeoutException().errorMsg.contains("超时"))
        val proxy = ProxyException(Request.Builder().url(url).build(), cause)
        assertTrue(proxy.toString().contains(url))
        assertArrayEquals(cause.stackTrace, proxy.stackTrace)
    }
}
