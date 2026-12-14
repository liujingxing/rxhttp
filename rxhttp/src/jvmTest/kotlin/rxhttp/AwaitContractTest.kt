package rxhttp

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.single
import org.junit.Assert.*
import org.junit.Test
import rxhttp.wrapper.RequestFactory
import rxhttp.wrapper.http.toHttpStatement
import rxhttp.wrapper.param.Param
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

    // 重复等待和并发等待都应获得独立的执行次数。
    @Test
    fun independentBudgets() = runBlocking {
        var calls = 0
        val failure = IOException("offline")
        val retrying = newAwait<Int> { yield(); calls++; throw failure }.retry(2)
        val failures = List(2) { async { retrying.awaitResult().exceptionOrNull() } }.awaitAll()
        failures.forEach { assertSame(failure, it) }
        assertEquals(6, calls)
        assertSame(failure, retrying.awaitResult().exceptionOrNull())
        assertEquals(9, calls)

        var repeats = 0
        val repeated = newAwait { ++repeats }.repeat(3)
        assertEquals(3, repeated.await())
        assertEquals(6, repeated.await())
    }

    // 同步失败且没有延时时，重试次数不受调用栈深度限制。
    @Test
    fun immediateFailures() = runBlocking {
        val failure = IOException("offline")
        var calls = 0
        val task = newAwait<Int> { calls++; throw failure }
        assertSame(failure, task.retry(10_000).awaitResult().exceptionOrNull())
        assertEquals(10_001, calls)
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
        var count = 0
        val engine = MockEngine {
            // 按收集次数依次返回两次成功、无正文及错误响应。
            when (++count) {
                1 -> respond("first")
                2 -> respond("second")
                3 -> respond("", HttpStatusCode.NoContent)
                else -> respond("bad", HttpStatusCode.BadRequest)
            }
        }
        HttpClient(engine).use { client ->
            val factory = RequestFactory { Param.get("https://example.test/").buildRequest().toHttpStatement(client, it) }
            val flow = factory.toFlowString()
            assertEquals(0, count)
            assertEquals("first", flow.single())
            assertEquals("second", flow.single())
            assertNull(factory.toAwaitString().toAwaitRxHttpResponse().await().body())
            val error = flow.toFlowRxHttpResponse().single()
            assertEquals(400, error.code())
            assertEquals("bad", error.errorBody()!!.decodeToString())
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

    // 非法缓冲区容量必须在收集前被拒绝；零间隔允许逐次上报。
    @Test
    fun progressGuards() {
        val flow = RequestFactory { error("unexpected call") }.toFlowString()
        assertThrows(IllegalArgumentException::class.java) { flow.toFlowProgress(capacity = -3) }
        assertNotNull(flow.toFlowProgress(capacity = 1, minPeriod = 0))
    }
}
