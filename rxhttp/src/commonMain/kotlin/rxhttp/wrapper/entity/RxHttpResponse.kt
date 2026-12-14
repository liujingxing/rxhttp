package rxhttp.wrapper.entity

import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsBytes
import io.ktor.http.Headers
import io.ktor.http.isSuccess
import kotlin.jvm.JvmStatic

/**
 * - Author: liujingxing
 * - Date: 2026-12-14 14:04:41 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
class RxHttpResponse<T> private constructor(
    private val response: HttpResponse,
    private val value: T?,
    private val errorBody: ByteArray?,
) {
    // 访问包装的 Ktor 响应。
    fun raw(): HttpResponse = response
    // 读取 HTTP 状态码。
    fun code(): Int = response.status.value
    // 读取 HTTP 状态说明。
    fun message(): String = response.status.description
    // 提供服务端返回的响应头。
    fun headers(): Headers = response.headers
    // 判断状态码是否处于成功范围。
    fun isSuccessful(): Boolean = response.status.isSuccess()
    // 获取已解析的成功结果。
    fun body(): T? = value
    // 获取失败响应保留的原始字节。
    fun errorBody(): ByteArray? = errorBody

    companion object {
        // 关联成功结果和响应元数据。
        @JvmStatic fun <T> success(body: T?, response: HttpResponse): RxHttpResponse<T> =
            RxHttpResponse(response, body, null)

        // 保存失败状态及可供稍后读取的错误正文。
        suspend fun <T> error(response: HttpResponse): RxHttpResponse<T> = error(response, response.bodyAsBytes())

        // 保存失败状态及可供稍后读取的错误正文。
        internal fun <T> error(response: HttpResponse, body: ByteArray): RxHttpResponse<T> =
            RxHttpResponse(response, null, body)
    }
}
