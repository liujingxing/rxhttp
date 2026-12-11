package rxhttp.wrapper.http

import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.forms.MultiPartFormDataContent
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.request
import io.ktor.http.ContentType
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.contentLength
import io.ktor.http.content.OutgoingContent
import io.ktor.http.content.PartData
import io.ktor.utils.io.ByteChannel
import io.ktor.utils.io.InternalAPI
import io.ktor.utils.io.readAvailable
import io.ktor.utils.io.writeFully
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.io.Buffer
import kotlinx.io.readByteArray
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import rxhttp.RxHttpPlugins
import rxhttp.internal.userAgent
import rxhttp.wrapper.utils.DebugOptions
import rxhttp.wrapper.utils.LogLevel
import rxhttp.wrapper.utils.LogUtil
import kotlin.time.TimeSource

private const val PREVIEW_LIMIT = 64 * 1024

internal class RequestLog(
    private val request: HttpRequestBuilder,
    private val options: DebugOptions,
    private val write: (LogLevel, String) -> Unit = { level, text -> LogUtil.print(options, level, text) },
) {
    private val start = TimeSource.Monotonic.markNow()

    fun request() = emit(LogLevel.DEBUG, "Request start log printing failed") {
        val body = (request.body as? OutgoingContent)?.takeUnless { it is OutgoingContent.NoContent }
        val url = request.url.build()
        val headers = Headers.build {
            appendAll(request.headers.build())
            if (!contains(HttpHeaders.Host)) {
                append(HttpHeaders.Host, "${url.host}:${url.port}")
            }
            if (body != null) {
                body.contentType?.let { if (!contains(HttpHeaders.ContentType)) append(HttpHeaders.ContentType, it.toString()) }
                body.contentLength?.let { if (!contains(HttpHeaders.ContentLength)) append(HttpHeaders.ContentLength, it.toString()) }
            }
        }
        buildString {
            appendLine("<------ $userAgent ktor request start ------>")
            appendLine("${request.method.value} $url")
            appendHeaders(headers)
            if (body != null) {
                appendLine()
                append(requestBody(body, headers))
            }
        }
    }

    suspend fun <T> response(response: HttpResponse, consume: suspend (HttpResponse) -> T): T {
        val headersMillis = start.elapsedNow().inWholeMilliseconds
        val status = response.status.value
        val contentLength = response.contentLength() ?: -1L
        val omitted = when {
            request.method == HttpMethod.Head || status in 100..199 ||
                status in setOf(204, 205, 304) -> "No Response Body"
            hasEncodedBody(response.headers) -> omittedBody(contentLength, "encoded body")
            !isText(response) -> omittedBody(contentLength, "non-text body")
            else -> null
        }
        if (omitted != null) {
            responseEnd(response, headersMillis, 0) { omitted }
            return consume(response)
        }
        return coroutineScope {
            val upstream = response.rawBodyChannel
            val content = ByteChannel(autoFlush = true)
            val preview = BodyPreview()
            val producer = launch {
                val chunk = ByteArray(8192)
                try {
                    while (true) {
                        val count = upstream.readAvailable(chunk)
                        upstream.closedCause?.let { throw it }
                        if (count < 0) break
                        if (count > 0) {
                            preview.append(chunk, count)
                            content.writeFully(chunk, 0, count)
                        }
                    }
                    preview.complete = true
                    content.flushAndClose()
                } catch (failure: Throwable) {
                    content.cancel(failure)
                }
            }
            try {
                consume(response.withContent(content))
            } finally {
                withContext(NonCancellable) { producer.cancelAndJoin() }
                val readMillis = start.elapsedNow().inWholeMilliseconds - headersMillis
                responseEnd(response, headersMillis, readMillis) {
                    preview.text(response.headers[HttpHeaders.ContentType]) { text ->
                        if (request.requestOptions.decoderEnabled) RxHttpPlugins.onResultDecoder(text) else text
                    }
                }
            }
        }
    }

    fun failure(cause: Throwable) = emit(LogLevel.ERROR, "Request error log printing failed") {
        "${request.method.value} ${request.url.buildString()}\n${cause.stackTraceToString()}"
    }

    private fun responseEnd(response: HttpResponse, requestMillis: Long, readMillis: Long, body: () -> String) =
        emit(LogLevel.INFO, "Request end log printing failed") {
            buildString {
                appendLine("<------ $userAgent ktor request end ------>")
                appendLine("${request.method.value} ${response.request.url}")
                appendLine()
                append("${response.version} ${response.status} ${requestMillis}ms")
                if (readMillis > 0) append(" ${readMillis}ms")
                appendLine()
                appendHeaders(response.headers)
                appendLine()
                append(body())
            }
        }

    private fun emit(level: LogLevel, errorMessage: String, text: () -> String) {
        if (!options.enabled) return
        try {
            write(level, text())
        } catch (failure: Throwable) {
            runCatching { write(LogLevel.ERROR, "$errorMessage\n${failure.stackTraceToString()}") }
        }
    }

    @OptIn(InternalAPI::class)
    private fun requestBody(body: OutgoingContent, headers: Headers): String {
        if (hasEncodedBody(headers)) return omittedBody(body.contentLength ?: -1, "encoded body")
        return when (body) {
            is OutgoingContent.NoContent -> ""
            is OutgoingContent.ContentWrapper -> requestBody(body.delegate(), headers)
            is MultiPartFormDataContent -> buildString {
                for (part in body.parts) {
                    appendLine("--${body.boundary}")
                    appendHeaders(part.headers)
                    appendLine()
                    if (part is PartData.FormItem) appendLine(part.value.take(1024))
                    else appendLine(omittedBody(part.headers[HttpHeaders.ContentLength]?.toLongOrNull() ?: -1, "streamed body"))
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
                }.text(body.contentType?.toString() ?: headers[HttpHeaders.ContentType]) { it }
            }
            else -> omittedBody(body.contentLength ?: -1, "streamed body")
        }
    }

    private fun StringBuilder.appendHeaders(headers: Headers) {
        headers.entries().forEach { (name, values) ->
            values.forEach { appendLine("$name: $it") }
        }
    }

    private fun isText(response: HttpResponse): Boolean {
        val header = response.headers[HttpHeaders.ContentType] ?: return false
        val contentType = runCatching { ContentType.parse(header) }.getOrNull() ?: return false
        val type = contentType.contentType.lowercase()
        val subtype = contentType.contentSubtype.lowercase()
        return when {
            type == "text" || subtype == "json" || subtype == "xml" ||
                subtype.endsWith("+json") || subtype.endsWith("+xml") -> true
            type in setOf("image", "audio", "video") || subtype == "zip" -> false
            else -> contentType.parameter("charset") != null && (response.contentLength() ?: -1L) < 1024 * 1024
        }
    }

    private fun hasEncodedBody(headers: Headers): Boolean {
        val encoding = headers[HttpHeaders.ContentEncoding] ?: return false
        return !encoding.equals("identity", true)
    }

    private fun omittedBody(length: Long, description: String): String = "(binary $length-byte $description omitted)"

    @OptIn(ExperimentalSerializationApi::class)
    private fun formatJson(text: String): String {
        if (options.indentSpaces < 0) return text
        val first = text.firstOrNull { !it.isWhitespace() }
        if (first != '{' && first != '[') return text
        return runCatching {
            val value = Json.parseToJsonElement(text)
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

        fun append(bytes: ByteArray, count: Int) {
            size += count
            val available = (PREVIEW_LIMIT - buffer.size).coerceAtLeast(0).toInt()
            buffer.write(bytes, 0, minOf(count, available))
        }

        fun text(contentType: String?, decode: (String) -> String): String {
            val charset = contentType?.let { runCatching { ContentType.parse(it).parameter("charset") }.getOrNull() }
            val text = decodeText(buffer.readByteArray(), charset)
            if (text.take(64).any { (it.code < 32 || it.code in 127..159) && !it.isWhitespace() }) {
                return omittedBody(size, "body")
            }
            if (size > PREVIEW_LIMIT) return "$text\n(body preview limited to $PREVIEW_LIMIT bytes)"
            if (!complete) return "$text\n(body preview, response closed before EOF)"
            return formatJson(decode(text))
        }
    }
}
