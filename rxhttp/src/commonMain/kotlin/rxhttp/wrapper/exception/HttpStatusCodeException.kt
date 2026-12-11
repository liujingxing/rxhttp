package rxhttp.wrapper.exception

import okhttp3.Response
import java.io.IOException

class HttpStatusCodeException(response: Response) : IOException(response.message) {
    private val protocol = response.protocol
    val statusCode = response.code
    val requestMethod = response.request.method
    val httpUrl = response.request.url
    val responseHeaders = response.headers
    val responseBody = response.body
    val requestUrl: String get() = httpUrl.toString()

    override fun getLocalizedMessage(): String = statusCode.toString()

    private var content: String? = null
    val result: String
        @Throws(IOException::class)
        get() {
            if (content == null) content = responseBody.string()
            return content!!
        }

    override fun toString(): String = "${javaClass.name}: $protocol $statusCode $message"
}
