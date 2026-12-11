package rxhttp.wrapper.entity

import okhttp3.Headers
import okhttp3.Response
import okhttp3.ResponseBody

class OkResponse<T> private constructor(
    private val rawResponse: Response,
    private val body: T?,
    private val errorBody: ResponseBody?,
) {
    fun raw(): Response = rawResponse
    fun code(): Int = rawResponse.code
    fun message(): String = rawResponse.message
    fun headers(): Headers = rawResponse.headers
    fun isSuccessful(): Boolean = rawResponse.isSuccessful
    fun body(): T? = body
    fun errorBody(): ResponseBody? = errorBody
    override fun toString(): String = rawResponse.toString()

    companion object {
        @JvmStatic
        fun <T> success(body: T?, rawResponse: Response?): OkResponse<T> {
            if (rawResponse == null) throw NullPointerException("rawResponse == null")
            require(rawResponse.isSuccessful) { "rawResponse must be successful response" }
            return OkResponse(rawResponse, body, null)
        }

        @JvmStatic
        fun <T> error(body: ResponseBody?, rawResponse: Response?): OkResponse<T> {
            if (body == null) throw NullPointerException("body == null")
            if (rawResponse == null) throw NullPointerException("rawResponse == null")
            require(!rawResponse.isSuccessful) { "rawResponse should not be successful response" }
            return OkResponse(rawResponse, null, body)
        }
    }
}
