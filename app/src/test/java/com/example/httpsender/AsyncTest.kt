package com.example.httpsender

import com.example.httpsender.entity.Url
import com.example.httpsender.entity.User
import io.reactivex.rxjava3.observers.TestObserver
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy.DISCONNECT_AFTER_REQUEST
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import rxhttp.RxHttpPlugins
import rxhttp.wrapper.entity.OkResponse
import rxhttp.wrapper.entity.ParameterizedTypeImpl
import rxhttp.wrapper.param.RxHttp
import java.io.IOException
import java.util.concurrent.TimeUnit.MILLISECONDS
import java.util.concurrent.TimeUnit.SECONDS

/**
 * - Author: liujingxing
 * - Date: 2026-12-14 16:35:35 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
class AsyncTest {
    private val server = MockWebServer()
    private val originalUrl = Url.baseUrl

    // 将生成的请求入口指向本地模拟服务。
    @Before
    fun setUp() {
        RxHttpPlugins.init(null).setDebug(true)
        Url.baseUrl = server.url("/").toString()
    }

    // 避免本地服务地址泄漏到其他用例。
    @After
    fun tearDown() {
        Url.baseUrl = originalUrl
        server.close()
    }

    // 先验证订阅仍在等待，再逐字节返回数据并校验完成状态。
    private fun <T : Any> awaitBody(observer: TestObserver<T>, body: String) {
        assertFalse(observer.await(1, SECONDS))
        server.enqueue(MockResponse().setBody(body).throttleBody(1, 100, MILLISECONDS))
        assertTrue(observer.await(4, SECONDS))
        observer.assertComplete().assertNoErrors().assertValueCount(1)
    }

    // 验证字符串响应和请求方法、路径。
    @Test
    fun success() {
        val observer = RxHttp.postForm("/test").toObservableString().test()
        val body = """{"code":100}"""
        awaitBody(observer, body)
        observer.assertValue(body)
        val request = server.takeRequest()
        assertEquals("/test", request.path)
        assertEquals("POST", request.method)
    }

    // 验证基本类型作为泛型列表元素时能被正确解析。
    @Test
    fun successList() {
        val observer = RxHttp.postForm("/test").toObservableList(Int::class.java).test()
        awaitBody(observer, "[1,2,3,4]")
        observer.assertValue(listOf(1, 2, 3, 4))
    }

    // 验证响应包装保留 HTTP 状态及用户信息。
    @Test
    fun successOKResponse() {
        val type = ParameterizedTypeImpl.get(OkResponse::class.java, User::class.java)
        val observer = RxHttp.postForm("/test").toObservable<OkResponse<User>>(type).test()
        awaitBody(observer, """{"token":"abcdefg"}""")
        val response = observer.values().single()
        assertEquals(200, response.code())
        assertEquals("abcdefg", response.body()?.token)
    }

    // 服务端收到请求后断开连接，订阅应收到 I/O 异常。
    @Test
    fun failure() {
        val observer = RxHttp.postForm("/test").toObservableString().test()
        assertFalse(observer.await(1, SECONDS))
        server.enqueue(MockResponse().setSocketPolicy(DISCONNECT_AFTER_REQUEST))
        observer.awaitDone(2, SECONDS).assertError(IOException::class.java)
    }
}
