package rxhttp.wrapper.parse

import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.request
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import rxhttp.wrapper.callback.OutputStreamFactory
import rxhttp.wrapper.callback.download
import rxhttp.wrapper.http.requestOptions
import rxhttp.wrapper.http.transferProgress
import kotlin.jvm.JvmOverloads

class StreamParser<T> @JvmOverloads constructor(
    private val factory: OutputStreamFactory<T>,
    private val append: Boolean = false,
) : Parser<T> {
    internal fun offsetSize(): Long = if (append) factory.offsetSize().coerceAtLeast(0) else 0

    override suspend fun onParse(response: HttpResponse): T {
        val offset = response.request.headers[HttpHeaders.Range]?.removePrefix("bytes=")
            ?.substringBefore('-')?.toLongOrNull() ?: 0
        val resumedBytes = if (response.status == HttpStatusCode.PartialContent) {
            offset - response.requestOptions.progressOffset
        } else {
            0
        }
        return download(response, factory, offset) { current, total ->
            response.transferProgress?.report(current - resumedBytes, if (total < 0) total else total - resumedBytes)
        }
    }
}
