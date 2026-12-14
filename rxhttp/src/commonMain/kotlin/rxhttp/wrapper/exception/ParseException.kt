package rxhttp.wrapper.exception

import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.request
import io.ktor.http.Headers
import io.ktor.http.Url
import kotlinx.io.IOException

/**
 * - Author: liujingxing
 * - Date: 2026-12-11 18:04:21 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
class ParseException @kotlin.jvm.JvmOverloads constructor(
    val errorCode: String,
    message: String?,
    val response: HttpResponse? = null,
) : IOException(message) {
    val httpUrl: Url? get() = response?.request?.url
    val url: String? get() = httpUrl?.toString()
    val requestMethod: String? get() = response?.request?.method?.value
    val responseHeaders: Headers? get() = response?.headers
}
