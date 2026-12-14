package rxhttp

import kotlinx.coroutines.*
import kotlinx.coroutines.flow.single
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.*
import org.junit.Test
import rxhttp.wrapper.CallFactory
import rxhttp.wrapper.callback.IConverter
import rxhttp.wrapper.converter.GsonConverter
import rxhttp.wrapper.intercept.CacheInterceptor
import rxhttp.wrapper.cache.CacheMode
import rxhttp.wrapper.cache.CacheStrategy
import java.io.IOException

/**
 * - Author: liujingxing
 * - Date: 2026-12-14 16:09:23 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
class AwaitContractTest {
    // 重试次数不包含初次执行，判定函数可以提前拒绝重试。
    @Test
    fun retryBudget() = runBlocking {
        var calls = 0
        val failure = IOException("offline")
        val task = newAwait<Int> { calls++; throw failure }
        assertSame(failure, task.retry(2).awaitResult().exceptionOrNull())
        assertEquals(3, calls)
        assertNull(task.retry(5) { false }.tryAwait())
        assertEquals(4, calls)
        assertEquals(42, task.onErrorReturnItem(42).await())
    }

    // 结果达到停止条件时终止重复执行，并检查每轮回调顺序。
    @Test
    fun repeatUntil() = runBlocking {
        var value = 0
        val events = mutableListOf<Int>()
        val source = newAwait { ++value }.onStart { events.add(0) }.onEach { events.add(it) }
        assertEquals(4, source.repeat(5) { it == 2 }.map { it * 2 }.asFlow().single())
        assertEquals(listOf(0, 1, 0, 2), events)
    }

    // 任务主动抛出自身的取消原因时，不能触发重试或执行错误回退。
    @Test
    fun cancellation() = runBlocking {
        var retries = 0
        var caught = false
        val job = launch(start = CoroutineStart.UNDISPATCHED) {
            val reason = CancellationException("stop")
            newAwait<Int> {
                currentCoroutineContext().cancel(reason)
                throw reason
            }.retry(1) { retries++; true }
                .safeAwait { caught = true; 0 }
        }
        job.cancelAndJoin()
        assertTrue(job.isCancelled)
        assertFalse(caught)
        assertEquals(0, retries)
    }

    // 每次收集都创建新请求，并分别验证普通、无正文及失败响应。
    @Test
    fun coldFlow() = runBlocking {
        MockWebServer().use { server ->
            server.enqueue(MockResponse().setBody("first"))
            server.enqueue(MockResponse().setBody("second"))
            server.enqueue(MockResponse().setResponseCode(204))
            server.enqueue(MockResponse().setResponseCode(400).setBody("bad"))
            val client = OkHttpClient.Builder()
                .addInterceptor(CacheInterceptor(CacheStrategy(CacheMode.ONLY_NETWORK))).build()
            val request = Request.Builder().url(server.url("/"))
                .tag(IConverter::class.java, GsonConverter.create()).build()
            val factory = object : CallFactory {
                // 为每次执行提供尚未消费的调用。
                override fun newCall() = client.newCall(request)
            }
            val flow = factory.toFlowString()
            assertEquals(0, server.requestCount)
            assertEquals("first", flow.single())
            assertEquals("second", flow.single())
            assertNull(factory.toAwaitString().toAwaitOkResponse().await().body())
            val error = flow.toFlowOkResponse().single()
            assertEquals(400, error.code())
            assertEquals("bad", error.errorBody()!!.string())
        }
    }

    // 记录当前边界：不同于任务自身取消原因的异常会传给错误回调。
    @Test
    fun distinctCancellationCause() = runBlocking {
        val wrapped = CancellationException("wrapped")
        var caught: Throwable? = null
        val job = launch(start = CoroutineStart.UNDISPATCHED) {
            newAwait<Int> {
                currentCoroutineContext().cancel(CancellationException("original"))
                throw wrapped
            }.safeAwait { caught = it; 0 }
        }
        job.join()
        assertTrue(job.isCancelled)
        assertSame(wrapped, caught)
    }

    // 参数校验和解析器能力检查必须先于实际网络调用。
    @Test
    fun progressGuards() {
        val factory = object : CallFactory {
            // 此处不应创建请求，确保校验失败时没有网络副作用。
            override fun newCall(): okhttp3.Call = error("unexpected call")
        }
        val flow = factory.toFlowString()
        // 只检查构建结果，收集 Flow 会掩盖延迟到请求阶段才抛出的异常。
        val invalidCapacity = runCatching { flow.toFlowProgress(capacity = 1) }
        val invalidPeriod = runCatching { flow.toFlowProgress(minPeriod = 0) }
        val unsupported = runCatching { flow.toFlowProgress() }
        assertTrue(invalidCapacity.exceptionOrNull() is IllegalArgumentException)
        assertTrue(invalidPeriod.exceptionOrNull() is IllegalArgumentException)
        assertTrue(unsupported.exceptionOrNull() is UnsupportedOperationException)
    }
}
