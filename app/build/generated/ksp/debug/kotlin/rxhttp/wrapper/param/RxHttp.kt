package rxhttp.wrapper.`param`

import com.example.httpsender.RxHttpManager.fastJsonConverter
import com.example.httpsender.RxHttpManager.simpleClient
import com.example.httpsender.RxHttpManager.xmlConverter
import com.example.httpsender.`param`.GetEncryptParam
import com.example.httpsender.`param`.PostEncryptFormParam
import com.example.httpsender.`param`.PostEncryptJsonParam
import com.example.httpsender.`param`.PostEncryptJsonParam1
import com.example.httpsender.entity.Url.baseUrl
import io.ktor.client.HttpClient
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.http.CacheControl
import io.ktor.http.Headers
import io.ktor.http.HeadersBuilder
import java.lang.Class
import kotlin.Any
import kotlin.Boolean
import kotlin.Deprecated
import kotlin.Long
import kotlin.String
import kotlin.Suppress
import kotlin.collections.List
import kotlin.collections.Map
import kotlin.jvm.JvmOverloads
import kotlin.jvm.JvmStatic
import kotlin.reflect.KClass
import rxhttp.RxHttpPlugins
import rxhttp.wrapper.cache.CacheMode
import rxhttp.wrapper.cache.CacheStrategy
import rxhttp.wrapper.callback.IConverter
import rxhttp.wrapper.http.RxHttpCall
import rxhttp.wrapper.utils.formatUrl

/**
 * Github
 * https://github.com/liujingxing/rxhttp
 * https://github.com/liujingxing/rxhttp/wiki/FAQ
 * https://github.com/liujingxing/rxhttp/wiki/更新日志
 */
public open class RxHttp<P : Param<P>, R : RxHttp<P, R>> protected constructor(
    public val `param`: P,
) : BaseRxHttp() {
    private var converter: IConverter? = null

    private var client: HttpClient? = null

    public var request: HttpRequestBuilder? = null

    public val url: String
        get() {
            addDefaultDomainIfAbsent()
            return param.url
        }

    public val simpleUrl: String
        get() = param.simpleUrl

    public val headers: Headers
        get() = param.headers

    public val headersBuilder: HeadersBuilder
        get() = param.headersBuilder

    public val cacheStrategy: CacheStrategy
        get() = param.cacheStrategy

    public val httpClient: HttpClient
        get() = client ?: RxHttpPlugins.getHttpClient()

    public fun connectTimeout(connectTimeout: Long): R {
        param.setConnectTimeoutMillis(connectTimeout)
        return self()
    }

    public fun readTimeout(readTimeout: Long): R {
        param.setReadTimeoutMillis(readTimeout)
        return self()
    }

    public fun requestTimeout(requestTimeout: Long): R {
        param.setRequestTimeoutMillis(requestTimeout)
        return self()
    }

    @Deprecated("Configure independent write timeouts on the Ktor engine.")
    public fun writeTimeout(writeTimeout: Long): R = throw UnsupportedOperationException("Configure the write timeout on the Ktor engine.")

    public fun setUrl(url: String): R {
        param.setUrl(url)
        return self()
    }

    /**
     * For example:
     *
     * ```
     * RxHttp.get("/service/{page}/...")
     *     .addPath("page", 1)
     *     ...
     * ```
     * url = /service/1/...
     */
    public fun addPath(name: String, `value`: Any): R {
        param.addPath(name, value)
        return self()
    }

    public fun addEncodedPath(name: String, `value`: Any): R {
        param.addEncodedPath(name, value)
        return self()
    }

    @JvmOverloads
    public fun setQuery(
        key: String,
        `value`: Any?,
        add: Boolean = true,
    ): R {
        if (add) param.setQuery(key, value)
        return self()
    }

    @JvmOverloads
    public fun setEncodedQuery(
        key: String,
        `value`: Any?,
        add: Boolean = true,
    ): R {
        if (add) param.setEncodedQuery(key, value)
        return self()
    }

    public fun removeAllQuery(key: String): R {
        param.removeAllQuery(key)
        return self()
    }

    public fun addQuery(key: String): R {
        param.addQuery(key, null)
        return self()
    }

    public fun addEncodedQuery(key: String): R {
        param.addEncodedQuery(key, null)
        return self()
    }

    @JvmOverloads
    public fun addQuery(
        key: String,
        `value`: Any?,
        add: Boolean = true,
    ): R {
        if (add) param.addQuery(key, value)
        return self()
    }

    @JvmOverloads
    public fun addEncodedQuery(
        key: String,
        `value`: Any?,
        add: Boolean = true,
    ): R {
        if (add) param.addEncodedQuery(key, value)
        return self()
    }

    public fun addAllQuery(key: String, list: List<*>): R {
        param.addAllQuery(key, list)
        return self()
    }

    public fun addAllEncodedQuery(key: String, list: List<*>): R {
        param.addAllEncodedQuery(key, list)
        return self()
    }

    public fun addAllQuery(map: Map<String, *>): R {
        param.addAllQuery(map)
        return self()
    }

    public fun addAllEncodedQuery(map: Map<String, *>): R {
        param.addAllEncodedQuery(map)
        return self()
    }

    @JvmOverloads
    public fun addHeader(line: String, add: Boolean = true): R {
        if (add) param.addHeader(line)
        return self()
    }

    /**
     * Add a header with the specified name and value. Does validation of header names, allowing non-ASCII values.
     */
    public fun addNonAsciiHeader(key: String, `value`: String): R {
        param.addNonAsciiHeader(key, value)
        return self()
    }

    /**
     * Set a header with the specified name and value. Does validation of header names, allowing non-ASCII values.
     */
    public fun setNonAsciiHeader(key: String, `value`: String): R {
        param.setNonAsciiHeader(key, value)
        return self()
    }

    @JvmOverloads
    public fun addHeader(
        key: String,
        `value`: String,
        add: Boolean = true,
    ): R {
        if (add) param.addHeader(key, value)
        return self()
    }

    public fun addAllHeader(headers: Map<String, String>): R {
        param.addAllHeader(headers)
        return self()
    }

    public fun addAllHeader(headers: Headers): R {
        param.addAllHeader(headers)
        return self()
    }

    public fun setHeader(key: String, `value`: String): R {
        param.setHeader(key, value)
        return self()
    }

    public fun setAllHeader(headers: Map<String, String>): R {
        param.setAllHeader(headers)
        return self()
    }

    @JvmOverloads
    public fun setRangeHeader(startIndex: Long, endIndex: Long = -1L): R = setRangeHeader(startIndex, endIndex, false)

    public fun setRangeHeader(startIndex: Long, connectLastProgress: Boolean): R = setRangeHeader(startIndex, -1, connectLastProgress)

    /**
     * 设置断点下载开始/结束位置
     * @param startIndex 断点下载开始位置
     * @param endIndex 断点下载结束位置，默认为-1，即默认结束位置为文件末尾
     * @param connectLastProgress 是否衔接上次的下载进度，该参数仅在带进度断点下载时生效
     */
    public fun setRangeHeader(
        startIndex: Long,
        endIndex: Long,
        connectLastProgress: Boolean,
    ): R {
        param.setRangeHeader(startIndex, endIndex, connectLastProgress)
        return self()
    }

    public fun removeAllHeader(key: String): R {
        param.removeAllHeader(key)
        return self()
    }

    public fun setHeadersBuilder(builder: HeadersBuilder): R {
        param.setHeadersBuilder(builder)
        return self()
    }

    /**
     * 设置单个接口是否需要添加公共参数,
     * 即是否回调[RxHttpPlugins.setOnParamAssembly]方法设置的接口, 默认为true
     */
    public fun setAssemblyEnabled(enabled: Boolean): R {
        param.setAssemblyEnabled(enabled)
        return self()
    }

    /**
     * 设置单个接口是否需要对Http返回的数据进行解码/解密,
     * 即是否回调[RxHttpPlugins.setResultDecoder]方法设置的接口, 默认为true
     */
    public fun setDecoderEnabled(enabled: Boolean): R {
        param.setDecoderEnabled(enabled)
        return self()
    }

    public fun isAssemblyEnabled(): Boolean = param.isAssemblyEnabled()

    public fun getHeader(key: String): String? = param.getHeader(key)

    public fun tag(tag: Any?): R {
        param.tag(tag)
        return self()
    }

    override fun <T : Any> tag(type: KClass<T>, tag: T?): R {
        param.tag(type, tag)
        return self()
    }

    public fun <T : Any> tag(type: Class<in T>, tag: T?): R {
        param.tag(type.kotlin, tag)
        return self()
    }

    public fun cacheControl(cacheControl: String): R {
        param.cacheControl(cacheControl)
        return self()
    }

    public fun cacheControl(cacheControl: CacheControl): R {
        param.cacheControl(cacheControl)
        return self()
    }

    public fun setCacheKey(cacheKey: String): R {
        param.setCacheKey(cacheKey)
        return self()
    }

    public fun setCacheValidTime(cacheValidTime: Long): R {
        param.setCacheValidTime(cacheValidTime)
        return self()
    }

    public fun setCacheMode(cacheMode: CacheMode): R {
        param.setCacheMode(cacheMode)
        return self()
    }

    override fun newCall(): RxHttpCall = RxHttpPlugins.newCall(buildRequest(), httpClient)

    public fun buildRequest(): HttpRequestBuilder {
        request?.let { return it }
        doOnStart()
        return param.buildRequest().also { request = it }
    }

    /**
     * 请求开始前内部调用，用于添加默认域名等操作
     */
    private fun doOnStart() {
        converter?.let { param.setConverter(it) }
        addDefaultDomainIfAbsent()
    }

    public fun setXmlConverter(): R = setConverter(xmlConverter)

    public fun setFastJsonConverter(): R = setConverter(fastJsonConverter)

    public fun setConverter(converter: IConverter): R {
        this.converter = converter
        return self()
    }

    public fun setHttpClient(httpClient: HttpClient): R {
        client = httpClient
        return self()
    }

    public fun setSimpleClient(): R = setHttpClient(simpleClient)

    /**
     * 给Param设置默认域名(如果缺席的话)，此方法会在请求发起前，被RxHttp内部调用
     */
    private fun addDefaultDomainIfAbsent() {
        val originUrl = param.simpleUrl
        if (originUrl.startsWith("http")) return
        setDomainIfAbsent(baseUrl)
    }

    public fun setDomainIfAbsent(domain: String): R {
        val newUrl = addDomainIfAbsent(param.simpleUrl, domain)
        param.setUrl(newUrl)
        return self()
    }

    private fun addDomainIfAbsent(url: String, domain: String): String = 
        if (url.startsWith("http")) {
            url
        } else if (url.startsWith("/")) {
            val finalUrl = if (domain.endsWith("/")) url.substring(1) else url
            "$domain$finalUrl"
        } else if (domain.endsWith("/")) {
            "$domain$url"
        } else {
            "$domain/$url"
        }

    @Suppress("UNCHECKED_CAST")
    private fun self(): R = this as R

    public companion object {
        /**
         * For example:
         *
         * ```
         * RxHttp.get("/service/%d/...", 1)
         *     .addQuery("size", 20)
         *     ...
         * ```
         *  url = /service/1/...?size=20
         */
        @JvmStatic
        public fun `get`(url: String, vararg formatArgs: Any?): RxHttpNoBodyParam = RxHttpNoBodyParam(Param.get(format(url, *formatArgs)))

        @JvmStatic
        public fun head(url: String, vararg formatArgs: Any?): RxHttpNoBodyParam = RxHttpNoBodyParam(Param.head(format(url, *formatArgs)))

        @JvmStatic
        public fun postBody(url: String, vararg formatArgs: Any?): RxHttpBodyParam = RxHttpBodyParam(Param.postBody(format(url, *formatArgs)))

        @JvmStatic
        public fun putBody(url: String, vararg formatArgs: Any?): RxHttpBodyParam = RxHttpBodyParam(Param.putBody(format(url, *formatArgs)))

        @JvmStatic
        public fun patchBody(url: String, vararg formatArgs: Any?): RxHttpBodyParam = RxHttpBodyParam(Param.patchBody(format(url, *formatArgs)))

        @JvmStatic
        public fun deleteBody(url: String, vararg formatArgs: Any?): RxHttpBodyParam = RxHttpBodyParam(Param.deleteBody(format(url, *formatArgs)))

        @JvmStatic
        public fun postForm(url: String, vararg formatArgs: Any?): RxHttpFormParam = RxHttpFormParam(Param.postForm(format(url, *formatArgs)))

        @JvmStatic
        public fun putForm(url: String, vararg formatArgs: Any?): RxHttpFormParam = RxHttpFormParam(Param.putForm(format(url, *formatArgs)))

        @JvmStatic
        public fun patchForm(url: String, vararg formatArgs: Any?): RxHttpFormParam = RxHttpFormParam(Param.patchForm(format(url, *formatArgs)))

        @JvmStatic
        public fun deleteForm(url: String, vararg formatArgs: Any?): RxHttpFormParam = RxHttpFormParam(Param.deleteForm(format(url, *formatArgs)))

        @JvmStatic
        public fun postJson(url: String, vararg formatArgs: Any?): RxHttpJsonParam = RxHttpJsonParam(Param.postJson(format(url, *formatArgs)))

        @JvmStatic
        public fun putJson(url: String, vararg formatArgs: Any?): RxHttpJsonParam = RxHttpJsonParam(Param.putJson(format(url, *formatArgs)))

        @JvmStatic
        public fun patchJson(url: String, vararg formatArgs: Any?): RxHttpJsonParam = RxHttpJsonParam(Param.patchJson(format(url, *formatArgs)))

        @JvmStatic
        public fun deleteJson(url: String, vararg formatArgs: Any?): RxHttpJsonParam = RxHttpJsonParam(Param.deleteJson(format(url, *formatArgs)))

        @JvmStatic
        public fun postJsonArray(url: String, vararg formatArgs: Any?): RxHttpJsonArrayParam = RxHttpJsonArrayParam(Param.postJsonArray(format(url, *formatArgs)))

        @JvmStatic
        public fun putJsonArray(url: String, vararg formatArgs: Any?): RxHttpJsonArrayParam = RxHttpJsonArrayParam(Param.putJsonArray(format(url, *formatArgs)))

        @JvmStatic
        public fun patchJsonArray(url: String, vararg formatArgs: Any?): RxHttpJsonArrayParam = RxHttpJsonArrayParam(Param.patchJsonArray(format(url, *formatArgs)))

        @JvmStatic
        public fun deleteJsonArray(url: String, vararg formatArgs: Any?): RxHttpJsonArrayParam = RxHttpJsonArrayParam(Param.deleteJsonArray(format(url, *formatArgs)))

        @JvmStatic
        public fun postEncryptJson(url: String, vararg formatArgs: Any?): RxHttpPostEncryptJsonParam = RxHttpPostEncryptJsonParam(PostEncryptJsonParam(format(url, *formatArgs)))

        @JvmStatic
        public fun postEncryptForm(url: String, vararg formatArgs: Any?): RxHttpPostEncryptFormParam = RxHttpPostEncryptFormParam(PostEncryptFormParam(format(url, *formatArgs)))

        @JvmStatic
        public fun postEncryptForm(
            url: String,
            method: Method,
            vararg formatArgs: Any?,
        ): RxHttpPostEncryptFormParam = RxHttpPostEncryptFormParam(PostEncryptFormParam(format(url, *formatArgs), method))

        @JvmStatic
        public fun getEncrypt(url: String, vararg formatArgs: Any?): RxHttpGetEncryptParam = RxHttpGetEncryptParam(GetEncryptParam(format(url, *formatArgs)))

        @JvmStatic
        public fun postEncryptJson1(url: String, vararg formatArgs: Any?): RxHttpPostEncryptJsonParam1 = RxHttpPostEncryptJsonParam1(PostEncryptJsonParam1(format(url, *formatArgs)))

        /**
         * Returns a formatted string using the specified format string and arguments.
         */
        private fun format(url: String, vararg formatArgs: Any?): String = formatUrl(url, *formatArgs)
    }
}
