package rxhttp.wrapper.http

import io.ktor.client.HttpClient
import io.ktor.client.plugins.expectSuccess
import io.ktor.client.plugins.onDownload
import io.ktor.client.plugins.onUpload
import io.ktor.client.plugins.pluginOrNull
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.statement.HttpStatement
import io.ktor.http.HttpHeaders
import io.ktor.http.content.OutgoingContent
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.job
import kotlinx.coroutines.withTimeout
import rxhttp.wrapper.RequestFactory
import rxhttp.wrapper.cache.CacheMode
import rxhttp.wrapper.cache.RxHttpCache
import rxhttp.wrapper.entity.ProgressReporter
import rxhttp.wrapper.parse.Parser
import rxhttp.wrapper.parse.RxHttpResponseParser
import rxhttp.wrapper.parse.StreamParser
import kotlin.time.Duration.Companion.milliseconds

/**
 * - Author: liujingxing
 * - Date: 2026-12-11 18:04:21 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */

// 每个语句持有独立的配置副本，用户的 Ktor 配置最后生效。
fun HttpRequestBuilder.toHttpStatement(
    client: HttpClient,
    block: HttpRequestBuilder.() -> Unit = {},
): HttpStatement {
    val builder = HttpRequestBuilder().takeFrom(this)
    val options = builder.attributes.computeIfAbsent(requestOptionsKey) { RequestOptions() }
    builder.expectSuccess = false
    options.timeouts.applyTo(builder)
    builder.configureUpload(options)
    builder.block()
    // 使用选定客户端的策略，显式缓存请求缺少插件时禁止回源。
    val cache = client.pluginOrNull(RxHttpCache)
    if (cache != null) cache.configureRequest(this, builder)
    else check(options.cacheStrategy.cacheMode == CacheMode.ONLY_NETWORK) {
        "Install RxHttpCache on the selected HttpClient"
    }
    return HttpStatement(builder, client)
}

// Ktor 每次上传使用独立的写协程，重复或并发执行同一个语句时分开统计速度。
private fun HttpRequestBuilder.configureUpload(options: RequestOptions) {
    val [period, callback] = options.uploadProgress ?: return
    val reporters = MutableStateFlow(emptyMap<Job, ProgressReporter>())
    onUpload { current, total ->
        val job = currentCoroutineContext().job
        val reporter = reporters.value[job] ?: ProgressReporter(period, callback::onProgress).also { created ->
            reporters.update { it + (job to created) }
            job.invokeOnCompletion { reporters.update { it - job } }
        }
        reporter.report(current, total ?: -1)
    }
}

// 每次等待或收集时重新读取本地文件长度，限时范围覆盖缓存、网络和解析。
internal suspend fun <T> RequestFactory.await(parser: Parser<T>, progress: ProgressReporter? = null): T {
    val stream = ((parser as? RxHttpResponseParser<*>)?.parser ?: parser) as? StreamParser<*>
    val offset = stream?.offsetSize() ?: 0
    var timeout: Long? = null
    val statement = prepareRequest {
        timeout = requestOptions.timeouts.request
        // 没有续传数据时保留手动设置的 Range。
        if (offset > 0) {
            headers[HttpHeaders.Range] = "bytes=$offset-"
            requestOptions = requestOptions.copy(progressOffset = offset)
        }
        // 文件下载按实际写入量报告进度，上传使用 Ktor 的传输回调。
        if (progress != null) {
            // 无请求正文时转发普通响应的下载进度。
            if (stream != null) {
                requestOptions = requestOptions.copy(downloadProgress = progress)
            } else if (body !is OutgoingContent.NoContent) {
                onUpload { current, total -> progress.report(current, total ?: -1) }
            } else {
                onDownload { current, total -> progress.report(current, total ?: -1) }
            }
        }
    }
    val deadline = timeout ?: return statement.execute { parser.onParse(it) }
    return withTimeout(deadline.milliseconds) { statement.execute { parser.onParse(it) } }
}
