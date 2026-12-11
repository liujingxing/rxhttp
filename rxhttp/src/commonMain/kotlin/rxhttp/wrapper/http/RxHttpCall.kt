package rxhttp.wrapper.http

import io.ktor.client.HttpClient
import io.ktor.client.plugins.expectSuccess
import io.ktor.client.plugins.onUpload
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.HttpStatement
import io.ktor.http.HttpHeaders
import io.ktor.http.content.OutgoingContent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.job
import kotlinx.coroutines.withTimeout
import rxhttp.RxHttpPlugins
import rxhttp.wrapper.cache.CacheMode
import rxhttp.wrapper.callback.ProgressCallback
import rxhttp.wrapper.entity.ProgressReporter
import rxhttp.wrapper.parse.Parser
import rxhttp.wrapper.parse.StreamParser
import rxhttp.wrapper.utils.LogUtil
import kotlin.time.Duration.Companion.milliseconds

class RxHttpCall internal constructor(
    request: HttpRequestBuilder,
    internal val client: HttpClient,
) {
    private val request = HttpRequestBuilder().takeFrom(request)
    private val started = MutableStateFlow(false)
    private val canceled = MutableStateFlow(false)

    internal fun requestTag(): Any? = request.tag()

    fun cancel() {
        canceled.value = true
        RxHttpPlugins.cancel(this)
    }

    suspend fun <T> await(parser: Parser<T>): T = await(parser, null)

    internal suspend fun <T> await(parser: Parser<T>, progress: ProgressReporter?): T {
        val offset = (parser as? StreamParser<*>)?.offsetSize() ?: 0
        return useResponse(offset, progress) { parser.onParse(it) }
    }

    suspend fun <T> useResponse(consume: suspend (HttpResponse) -> T): T = useResponse(0, null, consume)

    private suspend fun <T> useResponse(
        resumeOffset: Long,
        progress: ProgressReporter?,
        consume: suspend (HttpResponse) -> T,
    ): T = coroutineScope {
        check(started.compareAndSet(false, true)) { "Already executed" }
        RxHttpPlugins.register(this@RxHttpCall, currentCoroutineContext().job)
        try {
            if (canceled.value) throw CancellationException("RxHttp call canceled")
            val effectiveRequest = HttpRequestBuilder().takeFrom(request)
            val options = effectiveRequest.requestOptions
            if (resumeOffset > 0) {
                effectiveRequest.headers[HttpHeaders.Range] = "bytes=$resumeOffset-"
                effectiveRequest.requestOptions = options.copy(progressOffset = resumeOffset)
            }
            if (progress != null) effectiveRequest.setTransferProgress(progress)

            val debug = LogUtil.options()
            val log = if (debug.enabled) RequestLog(effectiveRequest, debug).also { it.request() } else null
            val network: suspend (suspend (HttpResponse) -> T) -> T = { reader ->
                executeNetwork(effectiveRequest, progress, reader)
            }
            suspend fun readResponse(): T {
                val reader: suspend (HttpResponse) -> T = { response ->
                    if (log == null) consume(response) else log.response(response, consume)
                }
                if (options.cacheStrategy.cacheMode == CacheMode.ONLY_NETWORK) return network(reader)
                val store = checkNotNull(RxHttpPlugins.getCache()) { "Configure a cache with RxHttpPlugins.setCache first" }
                val range = effectiveRequest.headers[HttpHeaders.Range]
                val cacheKey = options.cacheKey ?: effectiveRequest.url.buildString()
                val key = if (range == null) cacheKey else "$cacheKey\nRange: $range"
                return store.execute(options.cacheStrategy, key, effectiveRequest, client, network, reader)
            }
            val timeoutMillis = options.requestTimeoutMillis
            try {
                if (timeoutMillis == null) readResponse() else withTimeout(timeoutMillis.milliseconds) { readResponse() }
            } catch (failure: Throwable) {
                log?.failure(failure)
                throw failure
            }
        } finally {
            RxHttpPlugins.unregister(this@RxHttpCall)
        }
    }

    private suspend fun <T> executeNetwork(
        request: HttpRequestBuilder,
        progress: ProgressReporter?,
        reader: suspend (HttpResponse) -> T,
    ): T {
        val upload = progress ?: request.requestOptions.uploadProgress?.newReporter()
        request.expectSuccess = false
        request.configureTimeouts(client)
        if (upload != null && request.body !is OutgoingContent.NoContent) {
            request.onUpload { current, total -> upload.report(current, total ?: -1) }
        }
        return HttpStatement(request, client).execute(reader)
    }

    private fun Pair<Int, ProgressCallback>.newReporter(): ProgressReporter =
        ProgressReporter(first) { current, total, speed -> second.onProgress(current, total, speed) }
}
