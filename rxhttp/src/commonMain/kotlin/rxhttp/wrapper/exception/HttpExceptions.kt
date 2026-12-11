package rxhttp.wrapper.exception

import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.request
import io.ktor.http.Headers
import io.ktor.http.Url
import kotlinx.io.IOException

class HttpStatusCodeException(val response: HttpResponse, val result: String) :
    IOException("HTTP ${response.status} (${response.request.url})") {
    val statusCode: Int get() = response.status.value
    val httpUrl: Url get() = response.request.url
    val url: String get() = httpUrl.toString()
    val requestMethod: String get() = response.request.method.value
    val responseHeaders: Headers get() = response.headers
}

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
