package rxhttp.wrapper.param

import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.setBody
import io.ktor.http.CacheControl
import io.ktor.http.ContentType
import io.ktor.http.Headers
import io.ktor.http.HeadersBuilder
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.URLBuilder
import io.ktor.http.Url
import io.ktor.http.content.OutgoingContent
import io.ktor.http.contentType
import io.ktor.http.decodeURLPart
import io.ktor.http.encodeURLParameter
import io.ktor.http.encodeURLPathPart
import io.ktor.http.takeFrom
import io.ktor.util.AttributeKey
import io.ktor.util.reflect.TypeInfo
import kotlin.jvm.JvmStatic
import rxhttp.RxHttpPlugins
import rxhttp.wrapper.cache.CacheMode
import rxhttp.wrapper.cache.CacheStrategy
import rxhttp.wrapper.callback.ProgressCallback
import rxhttp.wrapper.entity.KeyValuePair
import rxhttp.wrapper.http.RequestOptions
import rxhttp.wrapper.http.RequestTimeouts
import rxhttp.wrapper.http.requestOptions

/**
 * - Author: liujingxing
 * - Date: 2026-12-11 18:04:21 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
abstract class Param<P : Param<P>>(url: String, val method: HttpMethod) : IParam<P>, IHeaders<P>, ICache<P> {
    private val requestBuilder = HttpRequestBuilder()
    var simpleUrl: String = url
        private set
    val url: String get() = getHttpUrl().toString()
    final override val headers: Headers get() = headersBuilder.build()
    final override val headersBuilder: HeadersBuilder get() = getRequestBuilder().headers
    val queryParam = mutableListOf<KeyValuePair>()
    val paths = mutableListOf<KeyValuePair>()
    final override val cacheStrategy: CacheStrategy = CacheStrategy()
    final override val cacheKey: String get() = cacheStrategy.cacheKey ?: buildCacheKey()
    final override val cacheMode: CacheMode get() = cacheStrategy.cacheMode
    final override val cacheValidTime: Long get() = cacheStrategy.cacheValidTime
    private var assemblyEnabled = true
    private var timeouts = RequestTimeouts()
    protected var uploadProgress: Pair<Int, ProgressCallback>? = null
    private var rangeProgressOffset = 0L

    // 为链式调用保留具体参数类型。
    @Suppress("UNCHECKED_CAST")
    protected fun self(): P = this as P

    // 按当前参数类型接收字段并保留链式调用。
    abstract override fun add(key: String, value: Any?): P
    // 批量合并输入中的有效字段。
    override fun addAll(map: Map<String, *>): P = self().also { map.forEach { (key, value) -> add(key, value) } }
    // 获取当前参数对应的请求体，无正文时返回空值。
    abstract fun getRequestBody(): Any?

    // 保留调用方传入的泛型实参，让 Ktor 在发送时选择序列化方式。
    protected open fun bodyType(value: Any): TypeInfo = TypeInfo(value::class)

    // 替换请求地址。
    final override fun setUrl(url: String): P = self().also { simpleUrl = url }
    // 登记需要编码的路径占位符。
    final override fun addPath(name: String, value: Any): P = self().also { paths.add(KeyValuePair(name, value)) }
    // 登记已经转义的路径片段。
    final override fun addEncodedPath(name: String, value: Any): P = self().also { paths.add(KeyValuePair(name, value, true)) }
    // 添加查询参数，保留同名项。
    final override fun addQuery(key: String, value: Any?): P = self().also { queryParam.add(KeyValuePair(key, value)) }
    // 追加已编码的查询参数。
    final override fun addEncodedQuery(key: String, value: Any?): P = self().also { queryParam.add(KeyValuePair(key, value, true)) }
    // 删除指定名称的全部查询项。
    final override fun removeAllQuery(key: String): P = self().also { queryParam.removeAll { pair -> pair.key == key } }
    // 替换同名查询项。
    final override fun setQuery(key: String, value: Any?): P = removeAllQuery(key).addQuery(key, value)
    // 用预编码参数替换同名查询项。
    final override fun setEncodedQuery(key: String, value: Any?): P = removeAllQuery(key).addEncodedQuery(key, value)
    // 批量追加查询参数。
    final override fun addAllQuery(key: String, values: List<*>?): P = self().also {
        (values ?: listOf(null)).forEach { value -> addQuery(key, value) }
    }
    // 批量合并已编码查询项。
    final override fun addAllEncodedQuery(key: String, values: List<*>?): P = self().also {
        (values ?: listOf(null)).forEach { value -> addEncodedQuery(key, value) }
    }
    // 批量追加查询参数。
    final override fun addAllQuery(map: Map<String, *>): P = self().also { map.forEach { (key, value) -> addQuery(key, value) } }
    // 批量合并已编码查询项。
    final override fun addAllEncodedQuery(map: Map<String, *>): P =
        self().also { map.forEach { (key, value) -> addEncodedQuery(key, value) } }

    // 将路径参数和查询串合并为请求地址。
    open fun getHttpUrl(): Url = resolveUrl(queryParam)
    // 替换路径占位符并区分无值参数与空值。
    protected fun resolveUrl(query: List<KeyValuePair>): Url {
        var path = simpleUrl
        paths.forEach { pair ->
            val value = pair.value.toString()
            // 已转义路径不再重复编码。
            val encoded = if (pair.isEncoded) value else value.encodeURLPathPart()
            require(encoded.split('/').none { segment -> segment.decodeURLPart() in setOf(".", "..") }) {
                "Path parameters cannot contain dot segments: ${pair.key}"
            }
            path = path.replace("{${pair.key}}", encoded)
        }
        val builder = URLBuilder(path)
        require(builder.protocol.name == "http" || builder.protocol.name == "https") { "Expected an HTTP(S) URL: $path" }
        require(builder.host.isNotEmpty()) { "Missing host in URL: $path" }
        return appendQuery(builder, query)
    }

    // 替换当前请求头构造器。
    final override fun setHeadersBuilder(builder: HeadersBuilder): P = self().also {
        val replacement = builder.build()
        headersBuilder.apply {
            clear()
            appendAll(replacement)
        }
    }
    // 读取指定请求头。
    final override fun getHeader(key: String): String? = headersBuilder[key]
    // 追加请求头并保留已有值。
    final override fun addHeader(key: String, value: String): P = self().also { headersBuilder.append(key, value.trim()) }
    // 追加请求头并保留已有值。
    final override fun addHeader(line: String): P {
        val index = line.indexOf(':')
        require(index > 0) { "Expected a header in the form Name: Value" }
        return addHeader(line.substring(0, index), line.substring(index + 1))
    }
    // 批量追加请求头。
    final override fun addAllHeader(map: Map<String, String>): P = self().also { map.forEach { (key, value) -> addHeader(key, value) } }
    // 批量追加请求头。
    final override fun addAllHeader(headers: Headers): P = self().also { headersBuilder.appendAll(headers) }
    // 替换同名请求头。
    final override fun setHeader(key: String, value: String): P = self().also { headersBuilder[key] = value.trim() }
    // 批量覆盖指定的请求头。
    final override fun setAllHeader(map: Map<String, String>): P = self().also { map.forEach { (key, value) -> setHeader(key, value) } }
    // 删除指定名称的所有请求头。
    final override fun removeAllHeader(key: String): P = self().also { headersBuilder.remove(key) }
    // 设置缓存控制头，空配置移除旧值。
    final override fun cacheControl(value: String): P = if (value.isEmpty()) removeAllHeader(HttpHeaders.CacheControl)
        else setHeader(HttpHeaders.CacheControl, value)
    // 设置缓存控制头，空配置移除旧值。
    final override fun cacheControl(value: CacheControl): P = cacheControl(value.toString())

    // 与原有 JVM 单参数重载一致，默认不累计此前的进度。
    final override fun setRangeHeader(startIndex: Long): P = setRangeHeader(startIndex, -1, false)

    // 复用完整区间校验，保持 Java 双参数调用入口。
    final override fun setRangeHeader(startIndex: Long, endIndex: Long): P = setRangeHeader(startIndex, endIndex, false)

    // 配置字节范围和续传进度起点。
    fun setRangeHeader(startIndex: Long, endIndex: Long = -1, connectLastProgress: Boolean = false): P {
        // 续传可选择是否累计已有进度。
        rangeProgressOffset = if (connectLastProgress) startIndex.coerceAtLeast(0) else 0
        // 负起点表示移除范围限制。
        if (startIndex < 0) return removeAllHeader(HttpHeaders.Range)
        // 无有效终点时请求到文件末尾。
        val end = if (endIndex >= startIndex) endIndex.toString() else ""
        return setHeader(HttpHeaders.Range, "bytes=$startIndex-$end")
    }

    // 属性只在本地传递，空值删除已有设置。
    final override fun <T : Any> attribute(key: AttributeKey<T>, value: T?): P = self().also {
        val attributes = getRequestBuilder().attributes
        if (value == null) attributes.remove(key) else attributes.put(key, value)
    }

    // 控制当前请求是否参与公共参数装配。
    final override fun setAssemblyEnabled(enabled: Boolean): P = self().also { assemblyEnabled = enabled }
    // 查询本次请求是否允许公共参数装配。
    final override fun isAssemblyEnabled(): Boolean = assemblyEnabled
    // 覆盖建立连接的等待时间。
    fun setConnectTimeoutMillis(millis: Long): P = self().also { timeouts = timeouts.copy(connect = validTimeout(millis)) }
    // 覆盖读取数据时的等待时间。
    fun setReadTimeoutMillis(millis: Long): P = self().also { timeouts = timeouts.copy(socket = validTimeout(millis)) }
    // 限制整个请求的执行时间。
    fun setRequestTimeoutMillis(millis: Long): P = self().also { timeouts = timeouts.copy(request = validTimeout(millis)) }

    // 检查超时值是否在允许范围内。
    private fun validTimeout(millis: Long): Long? {
        require(millis >= 0) { "Timeout must be non-negative: $millis" }
        return millis.takeIf { it > 0 }
    }

    // 使用调用方指定的缓存标识。
    final override fun setCacheKey(key: String?): P = self().also { cacheStrategy.cacheKey = key }
    // 选择本次请求的缓存读写顺序。
    final override fun setCacheMode(mode: CacheMode): P = self().also { cacheStrategy.cacheMode = mode }
    // 设置允许复用缓存的最长时间。
    final override fun setCacheValidTime(millis: Long): P = self().also { cacheStrategy.cacheValidTime = millis }
    // 持有已解析的请求地址，选定客户端后再过滤字段，不重复解析 URL。
    protected open fun cacheKeyFactory(url: Url): (Set<String>) -> String = queryCacheKey(url)

    // 只在启用缓存时构造过滤后的地址，保留同名参数的顺序与转义。
    protected fun queryCacheKey(
        url: Url,
        extra: ((Set<String>) -> List<KeyValuePair>)? = null,
    ): (Set<String>) -> String {
        val methodName = method.value
        return { excluded ->
            // 不需要过滤或追加字段时直接复用原始地址。
            val address = if (excluded.isEmpty() && extra == null) url.toString() else {
                val builder = URLBuilder(url)
                excluded.forEach { builder.parameters.remove(it) }
                appendQuery(builder, extra?.invoke(excluded).orEmpty()).toString()
            }
            "$methodName $address"
        }
    }

    // 在构建时绑定动态 JSON 正文，其他参数沿用自定义的键生成逻辑。
    private fun requestCacheKey(url: Url, body: Any): (Set<String>) -> String {
        val factory = cacheKeyFactory(url)
        // 仅内置 JSON 工厂需要复用已序列化的字段树。
        return if (factory is JsonCacheKey) factory.bind(body) else factory
    }

    // 未指定客户端时返回包含全部字段的默认键。
    fun buildCacheKey(): String = cacheKeyFactory(getHttpUrl())(emptySet())

    // 取得用于构建 Ktor 请求的配置。
    open fun getRequestBuilder(): HttpRequestBuilder = requestBuilder

    // 应用公共参数、请求头、正文及调用选项。
    fun buildRequest(): HttpRequestBuilder {
        RxHttpPlugins.onParamAssembly(this)
        val resolved = getHttpUrl()
        return HttpRequestBuilder().takeFrom(getRequestBuilder()).apply {
            url.takeFrom(resolved)
            method = this@Param.method
            this@Param.getRequestBody()?.let { value ->
                // 流、文件及已编码的表单直接发送。对象默认使用 JSON，允许请求指定其他媒体类型。
                if (value is OutgoingContent) {
                    setBody(value)
                } else {
                    // 保留用户提供的 XML 等媒体类型。
                    if (contentType() == null) contentType(ContentType.Application.Json)
                    setBody(value, this@Param.bodyType(value))
                }
            }
            requestOptions = RequestOptions(
                cacheStrategy = CacheStrategy(cacheStrategy),
                // 指定业务键时不读取正文，也不生成默认键。
                cacheKeyFactory = if (cacheStrategy.needsKey) requestCacheKey(resolved, body) else null,
                timeouts = timeouts,
                progressOffset = rangeProgressOffset,
                uploadProgress = uploadProgress,
            )
        }
    }

    companion object {

        // 创建 GET 无正文请求参数。
        @JvmStatic fun get(url: String) = NoBodyParam(url, HttpMethod.Get)
        // 创建 HEAD 无正文请求参数。
        @JvmStatic fun head(url: String) = NoBodyParam(url, HttpMethod.Head)
        // 创建 POST 原始正文请求参数。
        @JvmStatic fun postBody(url: String) = BodyParam(url, HttpMethod.Post)
        // 创建 PUT 原始正文请求参数。
        @JvmStatic fun putBody(url: String) = BodyParam(url, HttpMethod.Put)
        // 创建 PATCH 原始正文请求参数。
        @JvmStatic fun patchBody(url: String) = BodyParam(url, HttpMethod.Patch)
        // 创建 DELETE 原始正文请求参数。
        @JvmStatic fun deleteBody(url: String) = BodyParam(url, HttpMethod.Delete)
        // 创建 POST 表单请求参数。
        @JvmStatic fun postForm(url: String) = FormParam(url, HttpMethod.Post)
        // 创建 PUT 表单请求参数。
        @JvmStatic fun putForm(url: String) = FormParam(url, HttpMethod.Put)
        // 创建 PATCH 表单请求参数。
        @JvmStatic fun patchForm(url: String) = FormParam(url, HttpMethod.Patch)
        // 创建 DELETE 表单请求参数。
        @JvmStatic fun deleteForm(url: String) = FormParam(url, HttpMethod.Delete)
        // 创建 POST JSON 对象请求参数。
        @JvmStatic fun postJson(url: String) = JsonParam(url, HttpMethod.Post)
        // 创建 PUT JSON 对象请求参数。
        @JvmStatic fun putJson(url: String) = JsonParam(url, HttpMethod.Put)
        // 创建 PATCH JSON 对象请求参数。
        @JvmStatic fun patchJson(url: String) = JsonParam(url, HttpMethod.Patch)
        // 创建 DELETE JSON 对象请求参数。
        @JvmStatic fun deleteJson(url: String) = JsonParam(url, HttpMethod.Delete)
        // 创建 POST JSON 数组请求参数。
        @JvmStatic fun postJsonArray(url: String) = JsonArrayParam(url, HttpMethod.Post)
        // 创建 PUT JSON 数组请求参数。
        @JvmStatic fun putJsonArray(url: String) = JsonArrayParam(url, HttpMethod.Put)
        // 创建 PATCH JSON 数组请求参数。
        @JvmStatic fun patchJsonArray(url: String) = JsonArrayParam(url, HttpMethod.Patch)
        // 创建 DELETE JSON 数组请求参数。
        @JvmStatic fun deleteJsonArray(url: String) = JsonArrayParam(url, HttpMethod.Delete)
    }
}

// 地址和缓存键共用相同的参数转义规则。
private fun appendQuery(builder: URLBuilder, query: List<KeyValuePair>): Url {
    query.forEach { pair ->
        // 已编码键仍需防止注入查询分隔符。
        val key = if (pair.isEncoded) pair.key.safeEncodedParameter().replace("=", "%3D") else pair.key.encodeURLParameter()
        // 普通值需要编码，预编码值只处理危险分隔符。
        val value = pair.value?.toString()?.let { if (pair.isEncoded) it.safeEncodedParameter() else it.encodeURLParameter() }
        // 区分无值参数和空字符串参数。
        if (value == null) builder.encodedParameters.appendAll(key, emptyList())
        else builder.encodedParameters.append(key, value)
    }
    return builder.build()
}

// 保护查询分隔符并保留已有转义。
private fun String.safeEncodedParameter(): String =
    replace("&", "%26").replace("#", "%23").replace(" ", "%20")
