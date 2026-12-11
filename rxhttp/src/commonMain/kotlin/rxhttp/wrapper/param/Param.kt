package rxhttp.wrapper.param

import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.setBody
import io.ktor.http.CacheControl
import io.ktor.http.Headers
import io.ktor.http.HeadersBuilder
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.URLBuilder
import io.ktor.http.Url
import io.ktor.http.content.OutgoingContent
import io.ktor.http.encodeURLPathPart
import io.ktor.http.decodeURLPart
import io.ktor.http.encodeURLParameter
import io.ktor.http.takeFrom
import rxhttp.RxHttpPlugins
import rxhttp.wrapper.cache.CacheMode
import rxhttp.wrapper.cache.CacheStrategy
import rxhttp.wrapper.callback.IConverter
import rxhttp.wrapper.callback.ProgressCallback
import rxhttp.wrapper.entity.KeyValuePair
import rxhttp.wrapper.http.RequestOptions
import rxhttp.wrapper.http.requestOptions
import kotlin.jvm.JvmOverloads
import kotlin.jvm.JvmStatic
import kotlin.reflect.KClass

enum class Method {
    GET, HEAD, POST, PUT, PATCH, DELETE;

    fun isGet() = this == GET
    fun isHead() = this == HEAD
    fun isPost() = this == POST
    fun isPut() = this == PUT
    fun isPatch() = this == PATCH
    fun isDelete() = this == DELETE
}

abstract class Param<P : Param<P>>(url: String, val method: Method) {
    private val requestBuilder = HttpRequestBuilder()
    var simpleUrl: String = url
        private set
    val url: String get() = getHttpUrl().toString()
    val headers: Headers get() = headersBuilder.build()
    var headersBuilder: HeadersBuilder = HeadersBuilder()
        private set
    val queryParam = mutableListOf<KeyValuePair>()
    val paths = mutableListOf<KeyValuePair>()
    val cacheStrategy: CacheStrategy = RxHttpPlugins.getCacheStrategy()
    val cacheKey: String get() = cacheStrategy.cacheKey ?: buildCacheKey()
    val cacheMode: CacheMode get() = cacheStrategy.cacheMode
    val cacheValidTime: Long get() = cacheStrategy.cacheValidTime
    private val tags = mutableMapOf<KClass<*>, Any>()
    private var assemblyEnabled = true
    private var decoderEnabled = true
    private var converterOverride: IConverter? = null
    private var connectTimeout: Long? = null
    private var readTimeout: Long? = null
    private var requestTimeout: Long? = null
    protected var uploadProgress: Pair<Int, ProgressCallback>? = null
    private var rangeProgressOffset = 0L

    @Suppress("UNCHECKED_CAST")
    protected fun self(): P = this as P

    abstract fun add(key: String, value: Any?): P
    open fun addAll(map: Map<String, *>): P = self().also { map.forEach { (key, value) -> add(key, value) } }
    abstract fun getRequestBody(): OutgoingContent?

    fun setUrl(url: String): P = self().also { simpleUrl = url }
    fun addPath(name: String, value: Any): P = self().also { paths.add(KeyValuePair(name, value)) }
    fun addEncodedPath(name: String, value: Any): P = self().also { paths.add(KeyValuePair(name, value, true)) }
    fun addQuery(key: String, value: Any?): P = self().also { queryParam.add(KeyValuePair(key, value)) }
    fun addEncodedQuery(key: String, value: Any?): P = self().also { queryParam.add(KeyValuePair(key, value, true)) }
    fun removeAllQuery(key: String): P = self().also { queryParam.removeAll { pair -> pair.key == key } }
    fun setQuery(key: String, value: Any?): P = removeAllQuery(key).addQuery(key, value)
    fun setEncodedQuery(key: String, value: Any?): P = removeAllQuery(key).addEncodedQuery(key, value)
    fun addAllQuery(key: String, values: List<*>?): P = self().also {
        (values ?: listOf(null)).forEach { value -> addQuery(key, value) }
    }
    fun addAllEncodedQuery(key: String, values: List<*>?): P = self().also {
        (values ?: listOf(null)).forEach { value -> addEncodedQuery(key, value) }
    }
    fun addAllQuery(map: Map<String, *>): P = self().also { map.forEach { (key, value) -> addQuery(key, value) } }
    fun addAllEncodedQuery(map: Map<String, *>): P =
        self().also { map.forEach { (key, value) -> addEncodedQuery(key, value) } }

    open fun getHttpUrl(): Url = resolveUrl(queryParam)
    protected fun resolveUrl(query: List<KeyValuePair>): Url {
        var path = simpleUrl
        paths.forEach { pair ->
            val value = pair.value.toString()
            val encoded = if (pair.isEncoded) value else value.encodeURLPathPart()
            require(encoded.split('/').none { segment -> segment.decodeURLPart() in setOf(".", "..") }) {
                "Path parameters cannot contain dot segments: ${pair.key}"
            }
            path = path.replace("{${pair.key}}", encoded)
        }
        val builder = URLBuilder(path)
        require(builder.protocol.name == "http" || builder.protocol.name == "https") { "Expected an HTTP(S) URL: $path" }
        require(builder.host.isNotEmpty()) { "Missing host in URL: $path" }
        query.forEach { pair ->
            val key = if (pair.isEncoded) pair.key.safeEncodedParameter().replace("=", "%3D") else pair.key.encodeURLParameter()
            val value = pair.value?.toString()?.let { if (pair.isEncoded) it.safeEncodedParameter() else it.encodeURLParameter() }
            if (value == null) builder.encodedParameters.appendAll(key, emptyList())
            else builder.encodedParameters.append(key, value)
        }
        return builder.build()
    }

    private fun String.safeEncodedParameter(): String =
        replace("&", "%26").replace("#", "%23").replace(" ", "%20")

    fun setHeadersBuilder(builder: HeadersBuilder): P = self().also { headersBuilder = builder }
    fun getHeader(key: String): String? = headersBuilder[key]
    fun addHeader(key: String, value: String): P = self().also { headersBuilder.append(key, value.trim()) }
    fun addHeader(line: String): P {
        val index = line.indexOf(':')
        require(index > 0) { "Expected a header in the form Name: Value" }
        return addHeader(line.substring(0, index), line.substring(index + 1))
    }
    fun addNonAsciiHeader(key: String, value: String): P = addHeader(key, value)
    fun setNonAsciiHeader(key: String, value: String): P = setHeader(key, value)
    fun addAllHeader(map: Map<String, String>): P = self().also { map.forEach { (key, value) -> addHeader(key, value) } }
    fun addAllHeader(headers: Headers): P = self().also { headersBuilder.appendAll(headers) }
    fun setHeader(key: String, value: String): P = self().also { headersBuilder[key] = value.trim() }
    fun setAllHeader(map: Map<String, String>): P = self().also { map.forEach { (key, value) -> setHeader(key, value) } }
    fun removeAllHeader(key: String): P = self().also { headersBuilder.remove(key) }
    fun cacheControl(value: String): P = if (value.isEmpty()) removeAllHeader(HttpHeaders.CacheControl)
        else setHeader(HttpHeaders.CacheControl, value)
    fun cacheControl(value: CacheControl): P = cacheControl(value.toString())

    @JvmOverloads
    fun setRangeHeader(startIndex: Long, endIndex: Long = -1, connectLastProgress: Boolean = false): P {
        rangeProgressOffset = if (connectLastProgress) startIndex.coerceAtLeast(0) else 0
        if (startIndex < 0) return removeAllHeader(HttpHeaders.Range)
        val end = if (endIndex >= startIndex) endIndex.toString() else ""
        return setHeader(HttpHeaders.Range, "bytes=$startIndex-$end")
    }

    fun tag(tag: Any?): P = tag(Any::class, tag)
    fun tag(type: KClass<*>, tag: Any?): P = self().also {
        if (tag == null) tags.remove(type) else tags[type] = tag
    }

    fun setAssemblyEnabled(enabled: Boolean): P = self().also { assemblyEnabled = enabled }
    fun isAssemblyEnabled(): Boolean = assemblyEnabled
    fun setDecoderEnabled(enabled: Boolean): P = self().also { decoderEnabled = enabled }
    fun setConverter(converter: IConverter): P = self().also { converterOverride = converter }
    protected open fun getConverter(): IConverter = converterOverride ?: RxHttpPlugins.getConverter()
    protected fun convert(value: Any): OutgoingContent = getConverter().convert(value)
    fun setConnectTimeoutMillis(millis: Long): P = self().also { connectTimeout = validTimeout(millis) }
    fun setReadTimeoutMillis(millis: Long): P = self().also { readTimeout = validTimeout(millis) }
    fun setRequestTimeoutMillis(millis: Long): P = self().also { requestTimeout = validTimeout(millis) }

    private fun validTimeout(millis: Long): Long? {
        require(millis >= 0) { "Timeout must be non-negative: $millis" }
        return millis.takeIf { it > 0 }
    }

    fun setCacheKey(key: String?): P = self().also { cacheStrategy.cacheKey = key }
    fun setCacheMode(mode: CacheMode): P = self().also { cacheStrategy.cacheMode = mode }
    fun setCacheValidTime(millis: Long): P = self().also { cacheStrategy.cacheValidTime = millis }
    protected fun cachePairs(pairs: List<KeyValuePair>) = pairs.filterNot { it.key in RxHttpPlugins.getExcludeCacheKeys() }
    open fun buildCacheKey(): String = resolveUrl(cachePairs(queryParam)).toString()

    open fun getRequestBuilder(): HttpRequestBuilder = requestBuilder

    fun buildRequest(): HttpRequestBuilder {
        RxHttpPlugins.onParamAssembly(this)
        return HttpRequestBuilder().takeFrom(getRequestBuilder()).apply {
            url.takeFrom(getHttpUrl())
            method = HttpMethod(this@Param.method.name)
            headers.appendAll(this@Param.headers)
            getRequestBody()?.let { setBody(it) }
            requestOptions = RequestOptions(
                tags = tags.toMap(),
                cacheStrategy = CacheStrategy(cacheStrategy),
                cacheKey = if (cacheMode == CacheMode.ONLY_NETWORK) null else cacheKey,
                converter = getConverter(),
                decoderEnabled = decoderEnabled,
                connectTimeoutMillis = connectTimeout,
                readTimeoutMillis = readTimeout,
                requestTimeoutMillis = requestTimeout,
                progressOffset = rangeProgressOffset,
                uploadProgress = uploadProgress,
            )
        }
    }

    companion object {
        const val DATA_DECRYPT = "data-decrypt"

        @JvmStatic fun get(url: String) = NoBodyParam(url, Method.GET)
        @JvmStatic fun head(url: String) = NoBodyParam(url, Method.HEAD)
        @JvmStatic fun postBody(url: String) = BodyParam(url, Method.POST)
        @JvmStatic fun putBody(url: String) = BodyParam(url, Method.PUT)
        @JvmStatic fun patchBody(url: String) = BodyParam(url, Method.PATCH)
        @JvmStatic fun deleteBody(url: String) = BodyParam(url, Method.DELETE)
        @JvmStatic fun postForm(url: String) = FormParam(url, Method.POST)
        @JvmStatic fun putForm(url: String) = FormParam(url, Method.PUT)
        @JvmStatic fun patchForm(url: String) = FormParam(url, Method.PATCH)
        @JvmStatic fun deleteForm(url: String) = FormParam(url, Method.DELETE)
        @JvmStatic fun postJson(url: String) = JsonParam(url, Method.POST)
        @JvmStatic fun putJson(url: String) = JsonParam(url, Method.PUT)
        @JvmStatic fun patchJson(url: String) = JsonParam(url, Method.PATCH)
        @JvmStatic fun deleteJson(url: String) = JsonParam(url, Method.DELETE)
        @JvmStatic fun postJsonArray(url: String) = JsonArrayParam(url, Method.POST)
        @JvmStatic fun putJsonArray(url: String) = JsonArrayParam(url, Method.PUT)
        @JvmStatic fun patchJsonArray(url: String) = JsonArrayParam(url, Method.PATCH)
        @JvmStatic fun deleteJsonArray(url: String) = JsonArrayParam(url, Method.DELETE)
    }
}

abstract class AbstractParam<P : Param<P>>(url: String, method: Method) : Param<P>(url, method)

abstract class AbstractBodyParam<P : AbstractBodyParam<P>>(url: String, method: Method) :
    AbstractParam<P>(url, method) {
    fun buildRequestBody(): OutgoingContent? = getRequestBody()
    fun setProgressCallback(minPeriod: Int, callback: ProgressCallback): P =
        self().also { uploadProgress = minPeriod to callback }
}

open class NoBodyParam(url: String, method: Method) : AbstractParam<NoBodyParam>(url, method) {
    override fun add(key: String, value: Any?): NoBodyParam = addQuery(key, value)
    fun addEncoded(key: String, value: Any?): NoBodyParam = addEncodedQuery(key, value)
    fun addAllEncoded(map: Map<String, *>): NoBodyParam = addAllEncodedQuery(map)
    final override fun getRequestBody(): OutgoingContent? = null
}
