package rxhttp.wrapper.coroutines

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.transform
import rxhttp.wrapper.RequestFactory
import rxhttp.wrapper.entity.Progress
import rxhttp.wrapper.entity.ProgressReporter
import rxhttp.wrapper.entity.RxHttpResponse
import rxhttp.wrapper.http.await
import rxhttp.wrapper.parse.Parser
import rxhttp.wrapper.parse.RxHttpResponseParser

/**
 * - Author: liujingxing
 * - Date: 2026-12-11 18:04:21 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
class RequestFlow<T>(
    private val requestFactory: RequestFactory,
    private val parser: Parser<T>,
) : Flow<T> by flow({ emit(requestFactory.await(parser)) }) {
    // 为流结果附加原始响应信息。
    fun toFlowRxHttpResponse(): RequestFlow<RxHttpResponse<T?>> = RequestFlow(requestFactory, RxHttpResponseParser(parser))

    // 将进度转发给回调，仅向下游发送最终结果。
    fun onProgress(capacity: Int = 2, minPeriod: Int = 500, progress: suspend (Progress<T>) -> Unit): Flow<T> =
        toFlowProgress(capacity, minPeriod).transform { event ->
            // 结果事件与中间进度分开交付。
            if (event.isResult) {
                @Suppress("UNCHECKED_CAST")
                emit(event.result as T)
            } else progress(event)
        }

    // 将传输进度和最终结果合并到同一事件流。
    fun toFlowProgress(capacity: Int = 2, minPeriod: Int = 500): Flow<Progress<T>> =
        channelFlow {
            val reporter = ProgressReporter(minPeriod) { current, total, speed ->
                send(Progress(current, total, speed))
            }
            send(Progress(requestFactory.await(parser, reporter)))
        }.buffer(capacity)
}
