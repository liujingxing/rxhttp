package rxhttp.wrapper.http

import io.ktor.client.HttpClient
import io.ktor.client.call.HttpClientCall
import io.ktor.client.plugins.HttpClientPlugin
import io.ktor.client.plugins.logging.Logger as ClientLogger
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.HttpRequestPipeline
import io.ktor.client.request.HttpSendPipeline
import io.ktor.client.request.forms.MultiPartFormDataContent
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.request
import io.ktor.http.ContentType
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.content.OutgoingContent
import io.ktor.http.content.PartData
import io.ktor.http.contentLength
import io.ktor.util.AttributeKey
import io.ktor.util.pipeline.PipelinePhase
import io.ktor.utils.io.ByteReadChannel
import io.ktor.utils.io.InternalAPI
import io.ktor.utils.io.readAvailable
import kotlin.time.TimeSource
import kotlinx.coroutines.job
import kotlinx.io.Buffer
import kotlinx.io.readByteArray
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import rxhttp.internal.userAgent
import rxhttp.wrapper.utils.DebugOptions
import rxhttp.wrapper.utils.LogLevel
import rxhttp.wrapper.utils.writePlatformLog

/**
 * - Author: liujingxing
 * - Date: 2026-12-11 18:04:21 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */

// 在 Ktor 完成请求序列化后记录正文，响应仍在 RxHttp 消费时限量预览。
class RxHttpLogging private constructor(internal val options: DebugOptions) {
    class Config {
        var segmentPrint: Boolean = false
        var indentSpaces: Int = -1
        var logger: ClientLogger? = null
    }

    companion object : HttpClientPlugin<Config, RxHttpLogging> {
        override val key = AttributeKey<RxHttpLogging>("RxHttpLogging")
        private val callLog = AttributeKey<RequestLog>("RxHttpCallLog")

        // 每个客户端单独保存格式和输出目标。
        override fun prepare(block: Config.() -> Unit): RxHttpLogging {
            val config = Config().apply(block)
            return RxHttpLogging(DebugOptions(config.segmentPrint, config.indentSpaces, config.logger))
        }

        // 仅处理由 RxHttp 发起的调用，流式请求不预读。
        override fun install(plugin: RxHttpLogging, scope: HttpClient) {
            // 日志在缓存之前开始，插件安装顺序不影响命中和失败日志。
            val phase = PipelinePhase("RxHttpLogging")
            scope.requestPipeline.insertPhaseBefore(HttpRequestPipeline.Before, phase)
            scope.requestPipeline.intercept(phase) {
                // 同一客户端发送的普通 Ktor 请求跳过日志。
                if (!context.attributes.contains(requestOptionsKey)) return@intercept
                val log = RequestLog(context, plugin.options)
                context.attributes.put(callLog, log)
                try {
                    val response = (proceed() as HttpClientCall).response
                    subject = log.observe(response).call
                } catch (failure: Throwable) {
                    log.failure(failure)
                    throw failure
                }
            }
            scope.sendPipeline.intercept(HttpSendPipeline.Monitoring) {
                context.attributes.getOrNull(callLog)?.request(context, subject as? OutgoingContent)
            }
        }
    }
}

private const val PREVIEW_LIMIT = 64 * 1024

internal class RequestLog(
    private val request: HttpRequestBuilder,
    private val options: DebugOptions,
    private val write: (LogLevel, String) -> Unit = { level, text ->
        options.logger?.log(text) ?: writePlatformLog(options, level, text)
    },
) {
    private val start = TimeSource.Monotonic.markNow()

    private var started = false

    // 缓存命中或发送前失败时没有网络管线回调。
    private fun ensureStarted() {
        if (!started) request()
    }

    // 记录请求行、请求头和可安全读取的正文。
    fun request(
        request: HttpRequestBuilder = this.request,
        content: OutgoingContent? = request.body as? OutgoingContent,
    ) = emit(LogLevel.DEBUG, "Request start log printing failed") {
        started = true
        val body = content?.takeUnless { it is OutgoingContent.NoContent }
        val url = request.url.build()
        val headers = Headers.build {
            appendAll(request.headers.build())
            // 未显式设置主机时从请求地址补齐。
            if (!contains(HttpHeaders.Host)) {
                append(HttpHeaders.Host, "${url.host}:${url.port}")
            }
            // 存在正文时补充日志中的实体头。
            if (body != null) {
                // 优先保留调用方指定的媒体类型。
                body.contentType?.let { if (!contains(HttpHeaders.ContentType)) append(HttpHeaders.ContentType, it.toString()) }
                // 已指定的长度不应被正文估计值覆盖。
                body.contentLength?.let { if (!contains(HttpHeaders.ContentLength)) append(HttpHeaders.ContentLength, it.toString()) }
            }
        }
        buildString {
            appendLine("<------ $userAgent ktor request start ------>")
            appendLine("${request.method.value} $url")
            appendHeaders(headers)
            // 无正文时跳过预览。
            if (body != null) {
                appendLine()
                append(requestBody(body, headers))
            }
        }
    }

    // 记录有界响应预览并保持下游可读。
    fun observe(response: HttpResponse): HttpResponse {
        ensureStarted()
        val headersMillis = start.elapsedNow().inWholeMilliseconds
        val status = response.status.value
        val contentLength = response.contentLength() ?: -1L
        // 按请求方法、响应类型和编码决定能否预览。
        val omitted = when {
            request.method == HttpMethod.Head || status in 100..199 ||
                status in setOf(204, 205, 304) -> "No Response Body"
            hasEncodedBody(response.headers) -> omittedBody(contentLength, "encoded body")
            !isText(response) -> omittedBody(contentLength, "non-text body")
            else -> null
        }
        // 不可预览时保留原响应流。
        if (omitted != null) {
            responseEnd(response, headersMillis, 0) { omitted }
            return response
        }
        val preview = BodyPreview()
        val upstream = response.rawBodyChannel
        // 只跟随消费方读取，提前退出时不会留下等待写入的日志协程。
        response.coroutineContext.job.invokeOnCompletion {
            val readMillis = start.elapsedNow().inWholeMilliseconds - headersMillis
            responseEnd(response, headersMillis, readMillis) {
                preview.text(response.headers[HttpHeaders.ContentType])
            }
        }
        return response.withContent(PreviewChannel(upstream, preview))
    }

    @OptIn(InternalAPI::class)
    private inner class PreviewChannel(
        private val upstream: ByteReadChannel,
        private val preview: BodyPreview,
    ) : ByteReadChannel {
        override val readBuffer = Buffer()
        private val chunk = ByteArray(8192)
        override val closedCause get() = upstream.closedCause
        override val isClosedForRead get() = upstream.isClosedForRead && readBuffer.exhausted()

        // 每次仅复制满足读取所需的数据，并保留有界预览。
        override suspend fun awaitContent(min: Int): Boolean {
            while (readBuffer.size < min) {
                val count = upstream.readAvailable(chunk)
                upstream.closedCause?.let { throw it }
                // 源流结束后交付剩余字节。
                if (count < 0) break
                preview.append(chunk, count)
                readBuffer.write(chunk, 0, count)
            }
            preview.complete = upstream.isClosedForRead && closedCause == null
            return !readBuffer.exhausted()
        }

        // 将读取方的取消传给原始通道。
        override fun cancel(cause: Throwable?) = upstream.cancel(cause)
    }

    // 记录失败请求及异常信息。
    fun failure(cause: Throwable) = emit(LogLevel.ERROR, "Request error log printing failed") {
        ensureStarted()
        "${request.method.value} ${request.url.buildString()}\n${cause.stackTraceToString()}"
    }

    // 输出响应耗时和正文摘要。
    private fun responseEnd(response: HttpResponse, requestMillis: Long, readMillis: Long, body: () -> String) =
        emit(LogLevel.INFO, "Request end log printing failed") {
            buildString {
                appendLine("<------ $userAgent ktor request end ------>")
                appendLine("${request.method.value} ${response.request.url}")
                appendLine()
                append("${response.version} ${response.status} ${requestMillis}ms")
                // 耗时可测时才追加读取时间。
                if (readMillis > 0) append(" ${readMillis}ms")
                appendLine()
                appendHeaders(response.headers)
                appendLine()
                append(body())
            }
        }

    // 隔离日志格式化和输出异常。
    private fun emit(level: LogLevel, errorMessage: String, text: () -> String) {
        try {
            write(level, text())
        } catch (failure: Throwable) {
            try {
                write(LogLevel.ERROR, "$errorMessage\n${failure.stackTraceToString()}")
            } catch (_: Throwable) {
                // 接收器无法写入时结束回退，避免递归记录同一错误。
            }
        }
    }

    // 预览可重复读取的请求体，避免消耗上传流。
    @OptIn(InternalAPI::class)
    private fun requestBody(body: OutgoingContent, headers: Headers): String {
        // 编码后的请求体不能直接显示为文本。
        if (hasEncodedBody(headers)) return omittedBody(body.contentLength ?: -1, "encoded body")
        // 按正文类型选择安全的预览方式。
        return when (body) {
            is OutgoingContent.NoContent -> ""
            is OutgoingContent.ContentWrapper -> requestBody(body.delegate(), headers)
            is MultiPartFormDataContent -> buildString {
                for (part in body.parts) {
                    appendLine("--${body.boundary}")
                    appendHeaders(part.headers)
                    appendLine()
                    // 仅直接展示表单文本字段。
                    if (part is PartData.FormItem) appendLine(part.value.take(1024))
                    else appendLine(omittedBody(part.headers[HttpHeaders.ContentLength]?.toLongOrNull() ?: -1, "streamed body"))
                    // 预览到达上限后停止追加。
                    if (length >= PREVIEW_LIMIT) {
                        appendLine("(remaining multipart parts omitted)")
                        break
                    }
                }
                append("--${body.boundary}--")
            }
            is OutgoingContent.ByteArrayContent -> {
                val bytes = body.bytes()
                BodyPreview().apply {
                    append(bytes, bytes.size)
                    complete = true
                }.text(body.contentType?.toString() ?: headers[HttpHeaders.ContentType])
            }
            else -> omittedBody(body.contentLength ?: -1, "streamed body")
        }
    }

    // 按名称和值逐行输出消息头。
    private fun StringBuilder.appendHeaders(headers: Headers) {
        headers.entries().forEach { (name, values) ->
            // 认证与会话头默认脱敏，大小写不影响匹配。
            val sensitive = name.equals(HttpHeaders.Authorization, true) || name.equals(HttpHeaders.Cookie, true) ||
                name.equals(HttpHeaders.SetCookie, true) || name.equals(HttpHeaders.ProxyAuthorization, true)
            values.forEach { appendLine("$name: " + if (sensitive) "***" else it) }
        }
    }

    // 判断响应是否适合生成文本预览。
    private fun isText(response: HttpResponse): Boolean {
        // 缺失媒体类型时使用默认判断。
        val header = response.headers[HttpHeaders.ContentType] ?: return false
        // 格式无效时避免误解析正文。
        val contentType = runCatching { ContentType.parse(header) }.getOrNull() ?: return false
        val type = contentType.contentType.lowercase()
        val subtype = contentType.contentSubtype.lowercase()
        // 根据媒体类型识别可读文本。
        return when {
            type == "text" || subtype == "json" || subtype == "xml" ||
                subtype.endsWith("+json") || subtype.endsWith("+xml") -> true
            type in setOf("image", "audio", "video") || subtype == "zip" -> false
            else -> contentType.parameter("charset") != null && (response.contentLength() ?: -1L) < 1024 * 1024
        }
    }

    // 检查内容是否仍需解压或解码。
    private fun hasEncodedBody(headers: Headers): Boolean {
        // 未声明编码时按原始内容处理。
        val encoding = headers[HttpHeaders.ContentEncoding] ?: return false
        return !encoding.equals("identity", true)
    }

    // 以已知长度和省略原因代替正文。
    private fun omittedBody(length: Long, description: String): String = "(binary $length-byte $description omitted)"

    // 尝试按配置排版 JSON，无法处理时保留原文。
    @OptIn(ExperimentalSerializationApi::class)
    private fun formatJson(text: String): String {
        // 负缩进值表示保持原文。
        if (options.indentSpaces < 0) return text
        val first = text.firstOrNull { !it.isWhitespace() }
        // 普通文本无需尝试解析 JSON。
        if (first != '{' && first != '[') return text
        return runCatching {
            val value = Json.parseToJsonElement(text)
            // 只对数组和对象重新排版。
            if (value !is JsonObject && value !is JsonArray) return text
            Json {
                prettyPrint = true
                prettyPrintIndent = " ".repeat(options.indentSpaces)
            }.encodeToString(JsonElement.serializer(), value)
        }.getOrDefault(text)
    }

    private inner class BodyPreview {
        private val buffer = Buffer()
        private var size = 0L
        var complete = false

        // 在预览容量允许时保留收到的字节。
        fun append(bytes: ByteArray, count: Int) {
            size += count
            val available = (PREVIEW_LIMIT - buffer.size).coerceAtLeast(0).toInt()
            buffer.write(bytes, 0, minOf(count, available))
        }

        // 生成文本摘要并标明未完成或截断的情况。
        fun text(contentType: String?): String {
            val charset = contentType?.let { runCatching { ContentType.parse(it).parameter("charset") }.getOrNull() }
            val text = decodeText(buffer.readByteArray(), charset)
            // 含控制字符的内容可能为二进制数据。
            if (text.take(64).any { (it.code < 32 || it.code in 127..159) && !it.isWhitespace() }) {
                return omittedBody(size, "body")
            }
            // 超出预览上限时标明截断。
            if (size > PREVIEW_LIMIT) return "$text\n(body preview limited to $PREVIEW_LIMIT bytes)"
            // 未读完时提示预览不完整。
            if (!complete) return "$text\n(body preview, response closed before EOF)"
            return formatJson(text)
        }
    }
}
