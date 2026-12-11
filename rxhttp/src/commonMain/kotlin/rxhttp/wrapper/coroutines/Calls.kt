package rxhttp.wrapper.coroutines

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.AbstractFlow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.transform
import rxhttp.wrapper.CallFactory
import rxhttp.wrapper.entity.OkResponse
import rxhttp.wrapper.entity.Progress
import rxhttp.wrapper.entity.ProgressReporter
import rxhttp.wrapper.parse.OkResponseParser
import rxhttp.wrapper.parse.Parser

fun interface Await<T> {
    suspend fun await(): T
}

class CallAwait<T>(
    private val callFactory: CallFactory,
    private val parser: Parser<T>,
) : Await<T> {
    override suspend fun await(): T = callFactory.newCall().await(parser)

    fun toAwaitOkResponse(): CallAwait<OkResponse<T?>> = CallAwait(callFactory, OkResponseParser(parser))
}

@OptIn(ExperimentalCoroutinesApi::class)
class CallFlow<T>(
    private val callFactory: CallFactory,
    private val parser: Parser<T>,
) : AbstractFlow<T>() {
    override suspend fun collectSafely(collector: FlowCollector<T>) {
        collector.emit(callFactory.newCall().await(parser))
    }

    fun toFlowOkResponse(): CallFlow<OkResponse<T?>> = CallFlow(callFactory, OkResponseParser(parser))

    fun onProgress(capacity: Int = 2, minPeriod: Int = 500, progress: suspend (Progress<T>) -> Unit): Flow<T> =
        toFlowProgress(capacity, minPeriod).transform { event ->
            if (event.isResult) {
                @Suppress("UNCHECKED_CAST")
                emit(event.result as T)
            } else progress(event)
        }

    fun toFlowProgress(capacity: Int = 2, minPeriod: Int = 500): Flow<Progress<T>> =
        channelFlow {
            val reporter = ProgressReporter(minPeriod) { current, total, speed ->
                send(Progress(current, total, speed))
            }
            send(Progress(callFactory.newCall().await(parser, reporter)))
        }.buffer(capacity)
}
