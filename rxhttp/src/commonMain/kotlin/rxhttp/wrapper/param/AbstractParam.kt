package rxhttp.wrapper.param

import okhttp3.CacheControl
import okhttp3.Headers
import okhttp3.HttpUrl
import okhttp3.Request
import okhttp3.RequestBody
import rxhttp.RxHttpPlugins
import rxhttp.wrapper.cache.CacheMode
import rxhttp.wrapper.cache.CacheStrategy
import rxhttp.wrapper.callback.IConverter
import rxhttp.wrapper.entity.KeyValuePair
import rxhttp.wrapper.utils.BuildUtil
import rxhttp.wrapper.utils.CacheUtil
import java.io.IOException

abstract class AbstractParam<P : Param<P>>(
    private var url: String,
    private val method: Method,
) : Param<P>() {
    private var headerBuilder: Headers.Builder? = null
    private val requestBuilder = Request.Builder()
    private val cacheStrategy = RxHttpPlugins.getCacheStrategy()
    private var queryParam: MutableList<KeyValuePair>? = null
    private var paths: MutableList<KeyValuePair>? = null
    private var assemblyEnabled = true

    override fun setUrl(url: String): P {
        this.url = url
        return self()
    }

    override fun addPath(name: String?, value: Any?) = addPath(KeyValuePair(name, value))
    override fun addEncodedPath(name: String?, value: Any?) = addPath(KeyValuePair(name, value, true))

    private fun addPath(pair: KeyValuePair): P {
        if (paths == null) paths = ArrayList()
        paths!!.add(pair)
        return self()
    }

    override fun addQuery(key: String?, value: Any?) = addQuery(KeyValuePair(key, value))
    override fun addEncodedQuery(key: String?, value: Any?) = addQuery(KeyValuePair(key, value, true))

    private fun addQuery(pair: KeyValuePair): P {
        if (queryParam == null) queryParam = ArrayList()
        queryParam!!.add(pair)
        return self()
    }

    open fun getQueryParam() = queryParam
    open fun getPaths() = paths
    final override fun getUrl(): String = getHttpUrl().toString()
    final override fun getSimpleUrl(): String = url
    override fun getHttpUrl(): HttpUrl = BuildUtil.getHttpUrl(url, queryParam, paths)
    override fun getMethod(): Method = method
    final override fun getHeaders(): Headers? = headerBuilder?.build()

    final override fun getHeadersBuilder(): Headers.Builder {
        if (headerBuilder == null) headerBuilder = Headers.Builder()
        return headerBuilder!!
    }

    override fun setHeadersBuilder(builder: Headers.Builder?): P {
        headerBuilder = builder
        return self()
    }

    override fun cacheControl(cacheControl: CacheControl): P {
        requestBuilder.cacheControl(cacheControl)
        return self()
    }

    override fun <T> tag(type: Class<in T>, tag: T?): P {
        requestBuilder.tag(type, tag)
        return self()
    }

    final override fun setAssemblyEnabled(enabled: Boolean): P {
        assemblyEnabled = enabled
        return self()
    }

    final override fun isAssemblyEnabled() = assemblyEnabled
    open fun getRequestBuilder() = requestBuilder

    final override fun getCacheStrategy(): CacheStrategy {
        if (getCacheKey() == null) setCacheKey(buildCacheKey())
        return cacheStrategy
    }

    final override fun getCacheKey() = cacheStrategy.cacheKey

    final override fun setCacheKey(cacheKey: String?): P {
        cacheStrategy.cacheKey = cacheKey
        return self()
    }

    open fun buildCacheKey(): String {
        val pairs = CacheUtil.excludeCacheKey(getQueryParam())
        return BuildUtil.getHttpUrl(getSimpleUrl(), pairs, paths).toString()
    }

    final override fun getCacheValidTime() = cacheStrategy.cacheValidTime

    final override fun setCacheValidTime(cacheTime: Long): P {
        cacheStrategy.cacheValidTime = cacheTime
        return self()
    }

    final override fun getCacheMode() = cacheStrategy.cacheMode

    final override fun setCacheMode(cacheMode: CacheMode?): P {
        cacheStrategy.cacheMode = cacheMode
        return self()
    }

    final override fun buildRequest(): Request {
        RxHttpPlugins.onParamAssembly(this)
        return BuildUtil.buildRequest(this, requestBuilder)
    }

    protected open fun getConverter(): IConverter =
        getRequestBuilder().build().tag(IConverter::class.java)
            ?: throw NullPointerException("converter can not be null")

    protected fun convert(value: Any?): RequestBody = try {
        getConverter().convert(value)
    } catch (e: IOException) {
        throw IllegalArgumentException("Unable to convert $value to RequestBody", e)
    }

    override fun removeAllQuery(key: String?): P {
        remove(queryParam, key)
        return self()
    }

    protected open fun remove(list: MutableList<KeyValuePair>?, key: String?) {
        val iterator = list?.iterator() ?: return
        while (iterator.hasNext()) {
            if (iterator.next().key!!.equals(key)) iterator.remove()
        }
    }

    @Suppress("UNCHECKED_CAST")
    protected open fun self(): P = this as P
}
