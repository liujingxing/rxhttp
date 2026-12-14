package rxhttp.wrapper.http

import io.ktor.client.plugins.timeout
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.statement.HttpResponse
import io.ktor.util.AttributeKey
import rxhttp.wrapper.cache.CacheMode
import rxhttp.wrapper.cache.CacheStrategy
import rxhttp.wrapper.callback.ProgressCallback
import rxhttp.wrapper.entity.ProgressReporter

/**
 * - Author: liujingxing
 * - Date: 2026-12-11 18:04:21 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
internal data class RequestOptions(
    // 没有 Param 提供缓存键的原生构造器保持纯网络请求。
    val cacheStrategy: CacheStrategy = CacheStrategy(CacheMode.ONLY_NETWORK),
    val cacheKey: String? = null,
    val cacheKeyFactory: ((Set<String>) -> String)? = null,
    val timeouts: RequestTimeouts = RequestTimeouts(),
    val progressOffset: Long = 0,
    val downloadProgress: ProgressReporter? = null,
    val uploadProgress: Pair<Int, ProgressCallback>? = null,
)

// 参数修改时复制，已构建的请求保留原来的毫秒值。
internal data class RequestTimeouts(
    val connect: Long? = null,
    val socket: Long? = null,
    val request: Long? = null,
) {
    // Ktor 会写入客户端默认值，每次发送都单独创建配置。
    fun applyTo(builder: HttpRequestBuilder) {
        // 没有单独配置时保留请求构造器和客户端的默认行为。
        if (connect == null && socket == null && request == null) return
        builder.timeout {
            connectTimeoutMillis = connect
            socketTimeoutMillis = socket
            requestTimeoutMillis = request
        }
    }
}

internal val requestOptionsKey = AttributeKey<RequestOptions>("RxHttpRequestOptions")
private val defaultOptions = RequestOptions()

internal var HttpRequestBuilder.requestOptions: RequestOptions
    get() = attributes.getOrNull(requestOptionsKey) ?: defaultOptions
    set(value) = attributes.put(requestOptionsKey, value)

internal val HttpResponse.requestOptions: RequestOptions
    get() = call.attributes.getOrNull(requestOptionsKey) ?: defaultOptions
