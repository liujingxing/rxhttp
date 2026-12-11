package rxhttp.wrapper.entity

import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsBytes
import io.ktor.http.Headers
import io.ktor.http.isSuccess
import kotlin.jvm.JvmStatic

class OkResponse<T> private constructor(
    private val response: HttpResponse,
    private val value: T?,
    private val errorBody: ByteArray?,
) {
    fun raw(): HttpResponse = response
    fun code(): Int = response.status.value
    fun message(): String = response.status.description
    fun headers(): Headers = response.headers
    fun isSuccessful(): Boolean = response.status.isSuccess()
    fun body(): T? = value
    fun errorBody(): ByteArray? = errorBody

    companion object {
        @JvmStatic fun <T> success(body: T?, response: HttpResponse): OkResponse<T> = OkResponse(response, body, null)
        suspend fun <T> error(response: HttpResponse): OkResponse<T> = error(response, response.bodyAsBytes())

        internal fun <T> error(response: HttpResponse, body: ByteArray): OkResponse<T> =
            OkResponse(response, null, body)
    }
}
