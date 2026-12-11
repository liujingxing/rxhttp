package rxhttp

import okhttp3.OkHttpClient
import rxhttp.wrapper.cache.CacheManager
import rxhttp.wrapper.cache.CacheMode
import rxhttp.wrapper.cache.CacheStrategy
import rxhttp.wrapper.cache.InternalCache
import rxhttp.wrapper.callback.Consumer
import rxhttp.wrapper.callback.Function
import rxhttp.wrapper.callback.IConverter
import rxhttp.wrapper.converter.GsonConverter
import rxhttp.wrapper.param.Param
import rxhttp.wrapper.utils.LogUtil
import java.io.File
import java.io.IOException
import java.util.Collections

class RxHttpPlugins private constructor() {
    private var okClient: OkHttpClient? = null
    private var onParamAssembly: Consumer<in Param<*>>? = null
    private var decoder: Function<String, String>? = null
    private var converter: IConverter = GsonConverter.create()
    private var excludeCacheKeys: List<String> = Collections.emptyList()
    private var cache: InternalCache? = null
    private var cacheStrategy = CacheStrategy(CacheMode.ONLY_NETWORK)

    @JvmOverloads
    fun setDebug(debug: Boolean, segmentPrint: Boolean = false, indentSpaces: Int = -1): RxHttpPlugins {
        LogUtil.setDebug(debug, segmentPrint, indentSpaces)
        return this
    }

    fun setOnParamAssembly(onParamAssembly: Consumer<in Param<*>>?) = apply {
        this.onParamAssembly = onParamAssembly
    }

    fun setResultDecoder(decoder: Function<String, String>?) = apply { this.decoder = decoder }

    fun setConverter(converter: IConverter?) = apply {
        require(converter != null) { "converter can not be null" }
        this.converter = converter
    }

    fun setCache(directory: File, maxSize: Long, cacheValidTime: Long) =
        setCache(directory, maxSize, CacheMode.ONLY_NETWORK, cacheValidTime)

    @JvmOverloads
    fun setCache(
        directory: File, maxSize: Long, cacheMode: CacheMode? = CacheMode.ONLY_NETWORK,
        cacheValidTime: Long = Long.MAX_VALUE,
    ): RxHttpPlugins {
        require(maxSize > 0) { "maxSize > 0 required but it was $maxSize" }
        cache = CacheManager(directory, maxSize).internalCache
        cacheStrategy = CacheStrategy(cacheMode, cacheValidTime)
        return this
    }

    fun setExcludeCacheKeys(vararg keys: String) = apply { excludeCacheKeys = keys.asList() }

    companion object {
        private val plugins = RxHttpPlugins()

        @JvmStatic
        fun init(okHttpClient: OkHttpClient?): RxHttpPlugins {
            plugins.okClient = okHttpClient
            return plugins
        }

        @JvmStatic fun isInit() = plugins.okClient != null

        @JvmStatic
        fun getOkHttpClient(): OkHttpClient {
            if (plugins.okClient == null) init(OkHttpClient.Builder().build())
            return plugins.okClient!!
        }

        @JvmStatic fun newOkClientBuilder() = getOkHttpClient().newBuilder()
        @JvmStatic fun getConverter() = plugins.converter

        @JvmStatic
        fun onParamAssembly(source: Param<*>) {
            if (!source.isAssemblyEnabled()) return
            plugins.onParamAssembly?.accept(source)
        }

        @JvmStatic
        @Throws(IOException::class)
        fun onResultDecoder(source: String): String {
            val f = plugins.decoder
            return if (f != null) f.apply(source) else source
        }

        @JvmStatic fun getCacheStrategy() = CacheStrategy(plugins.cacheStrategy)
        @JvmStatic fun getCache() = plugins.cache

        @JvmStatic
        fun getCacheOrThrow(): InternalCache = requireNotNull(plugins.cache) {
            "Call 'setCache(File,long)' method to set the cache directory and size before using the cache"
        }

        @JvmStatic fun getExcludeCacheKeys() = plugins.excludeCacheKeys
        @JvmStatic fun cancelAll() = cancelAll(plugins.okClient)
        @JvmStatic fun cancelAll(tag: Any?) = cancelAll(plugins.okClient, tag)

        @JvmStatic
        fun cancelAll(okClient: OkHttpClient?) {
            okClient?.dispatcher?.cancelAll()
        }

        @JvmStatic
        fun cancelAll(okClient: OkHttpClient?, tag: Any?) {
            if (tag == null || okClient == null) return
            val dispatcher = okClient.dispatcher
            for (call in dispatcher.queuedCalls()) {
                if (tag == call.request().tag()) call.cancel()
            }
            for (call in dispatcher.runningCalls()) {
                if (tag == call.request().tag()) call.cancel()
            }
        }
    }
}
