package rxhttp.wrapper.http

import io.ktor.client.HttpClient
import io.ktor.client.plugins.timeout
import io.ktor.client.request.HttpRequest
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.statement.HttpResponse
import io.ktor.util.AttributeKey
import rxhttp.internal.supportsConnectTimeout
import rxhttp.wrapper.cache.CacheMode
import rxhttp.wrapper.cache.CacheStrategy
import rxhttp.wrapper.callback.IConverter
import rxhttp.wrapper.callback.ProgressCallback
import rxhttp.wrapper.entity.ProgressReporter
import kotlin.reflect.KClass

internal data class RequestOptions(
    val tags: Map<KClass<*>, Any> = emptyMap(),
    val cacheStrategy: CacheStrategy = CacheStrategy(CacheMode.ONLY_NETWORK),
    val cacheKey: String? = null,
    val converter: IConverter? = null,
    val decoderEnabled: Boolean = true,
    val connectTimeoutMillis: Long? = null,
    val readTimeoutMillis: Long? = null,
    val requestTimeoutMillis: Long? = null,
    val progressOffset: Long = 0,
    val uploadProgress: Pair<Int, ProgressCallback>? = null,
)

private val requestOptionsKey = AttributeKey<RequestOptions>("RxHttpRequestOptions")
private val progressKey = AttributeKey<ProgressReporter>("RxHttpProgressReporter")
private val defaultOptions = RequestOptions()

internal var HttpRequestBuilder.requestOptions: RequestOptions
    get() = attributes.getOrNull(requestOptionsKey) ?: defaultOptions
    set(value) = attributes.put(requestOptionsKey, value)

internal fun HttpRequestBuilder.configureTimeouts(client: HttpClient) {
    val options = requestOptions
    val connect = options.connectTimeoutMillis
    require(connect == null || supportsConnectTimeout(client)) { "The selected engine has no per-request connect timeout" }
    if (connect == null && options.readTimeoutMillis == null && options.requestTimeoutMillis == null) return
    timeout {
        connectTimeoutMillis = connect
        socketTimeoutMillis = options.readTimeoutMillis
        requestTimeoutMillis = options.requestTimeoutMillis
    }
}

internal val HttpResponse.requestOptions: RequestOptions
    get() = call.attributes.getOrNull(requestOptionsKey) ?: defaultOptions

internal fun HttpRequestBuilder.setTransferProgress(reporter: ProgressReporter) {
    attributes.put(progressKey, reporter)
}

internal val HttpResponse.transferProgress: ProgressReporter?
    get() = call.attributes.getOrNull(progressKey)

fun HttpRequestBuilder.tag(): Any? = tag(Any::class)

@Suppress("UNCHECKED_CAST")
fun <T : Any> HttpRequestBuilder.tag(type: KClass<T>): T? = requestOptions.tags[type] as T?

fun HttpRequest.tag(): Any? = tag(Any::class)

@Suppress("UNCHECKED_CAST")
fun <T : Any> HttpRequest.tag(type: KClass<T>): T? =
    attributes.getOrNull(requestOptionsKey)?.tags?.get(type) as T?
