package rxhttp.wrapper.exception

import okhttp3.Response
import java.io.IOException

open class ParseException(code: String, message: String?, response: Response) : IOException(message) {
    private val codeValue = code
    private val url = response.request.url
    open val errorCode: String get() = codeValue
    open val requestMethod = response.request.method
    open val httpUrl get() = url
    open val requestUrl: String get() = url.toString()
    open val responseHeaders = response.headers

    override fun getLocalizedMessage(): String? = codeValue

    override fun toString(): String {
        var result = "${javaClass.name}: code is $codeValue"
        val detail = message
        if (detail != null && detail.trim { it <= ' ' }.isNotEmpty()) result += ", $detail"
        return result
    }
}
