package rxhttp

import io.ktor.client.HttpClient
import io.ktor.client.request.HttpRequestBuilder
import rxhttp.internal.RxHttpPluginsPlatform
import rxhttp.internal.createDefaultClient
import rxhttp.internal.defaultConverter
import rxhttp.wrapper.cache.CacheMode
import rxhttp.wrapper.cache.CacheStore
import rxhttp.wrapper.cache.CacheStrategy
import rxhttp.wrapper.callback.Consumer
import rxhttp.wrapper.callback.Function
import rxhttp.wrapper.callback.IConverter
import rxhttp.wrapper.http.RxHttpCall
import rxhttp.wrapper.param.Param
import rxhttp.wrapper.utils.LogUtil
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlin.jvm.JvmOverloads
import kotlin.jvm.JvmStatic

class RxHttpPlugins private constructor() : RxHttpPluginsPlatform() {
    private val config = MutableStateFlow(Config())
    private val calls = MutableStateFlow<Map<RxHttpCall, Job>>(emptyMap())

    private data class Config(
        val client: HttpClient? = null,
        val converter: IConverter = defaultConverter(),
        val assembly: Consumer<in Param<*>>? = null,
        val decoder: Function<String, String>? = null,
        val cache: CacheStore? = null,
        val cacheStrategy: CacheStrategy = CacheStrategy(CacheMode.ONLY_NETWORK),
        val excludedKeys: List<String> = emptyList(),
    )

    @JvmOverloads
    fun setDebug(debug: Boolean, segmentPrint: Boolean = false, indentSpaces: Int = -1): RxHttpPlugins = apply {
        LogUtil.setDebug(debug, segmentPrint, indentSpaces)
    }

    fun setOnParamAssembly(assembly: Consumer<in Param<*>>?): RxHttpPlugins = apply {
        config.update { it.copy(assembly = assembly) }
    }

    fun setResultDecoder(decoder: Function<String, String>?): RxHttpPlugins = apply {
        config.update { it.copy(decoder = decoder) }
    }

    fun setConverter(converter: IConverter): RxHttpPlugins = apply {
        config.update { it.copy(converter = converter) }
    }

    @JvmOverloads
    fun setCache(directory: String, maxSize: Long, mode: CacheMode = CacheMode.ONLY_NETWORK,
                 cacheValidTime: Long = Long.MAX_VALUE): RxHttpPlugins =
        configureCache(directory, maxSize, mode, cacheValidTime)

    override fun configureCache(directory: String, maxSize: Long, mode: CacheMode, validTime: Long): RxHttpPlugins = apply {
        val strategy = CacheStrategy(mode, validTime)
        val cache = CacheStore(directory, maxSize)
        config.update { it.copy(cache = cache, cacheStrategy = strategy) }
    }

    fun setCache(directory: String, maxSize: Long, cacheValidTime: Long): RxHttpPlugins =
        setCache(directory, maxSize, CacheMode.ONLY_NETWORK, cacheValidTime)

    fun setExcludeCacheKeys(vararg keys: String): RxHttpPlugins = apply {
        config.update { it.copy(excludedKeys = keys.toList()) }
    }

    companion object {
        private val plugins = RxHttpPlugins()

        @JvmStatic
        fun init(client: HttpClient): RxHttpPlugins = plugins.apply {
            config.update { it.copy(client = client) }
        }

        @JvmStatic
        fun isInit(): Boolean = plugins.config.value.client != null

        @JvmStatic
        fun getHttpClient(): HttpClient {
            var current = plugins.config.value
            current.client?.let { return it }
            val client = createDefaultClient()
            do {
                if (plugins.config.compareAndSet(current, current.copy(client = client))) return client
                current = plugins.config.value
            } while (current.client == null)
            client.close()
            return checkNotNull(current.client)
        }

        @JvmStatic fun getConverter(): IConverter = plugins.config.value.converter
        @JvmStatic fun getCacheStrategy(): CacheStrategy = CacheStrategy(plugins.config.value.cacheStrategy)
        @JvmStatic fun getCache(): CacheStore? = plugins.config.value.cache
        @JvmStatic fun getExcludeCacheKeys(): List<String> = plugins.config.value.excludedKeys
        @JvmStatic fun isDebug(): Boolean = LogUtil.isDebug()

        @JvmStatic
        fun onParamAssembly(source: Param<*>) {
            if (source.isAssemblyEnabled()) plugins.config.value.assembly?.accept(source)
        }

        @JvmStatic
        fun onResultDecoder(source: String): String = plugins.config.value.decoder?.apply(source) ?: source

        @JvmStatic
        @JvmOverloads
        fun newCall(request: HttpRequestBuilder, client: HttpClient = getHttpClient()): RxHttpCall =
            RxHttpCall(request, client)

        @JvmStatic
        fun cancelAll() {
            cancelCalls { true }
        }

        @JvmStatic
        fun cancelAll(tag: Any?) {
            if (tag == null) return
            cancelCalls { it.requestTag() == tag }
        }

        @JvmStatic
        @JvmOverloads
        fun cancelAll(client: HttpClient?, tag: Any? = null) {
            if (client == null) return
            cancelCalls { it.client === client && (tag == null || it.requestTag() == tag) }
        }

        private inline fun cancelCalls(matches: (RxHttpCall) -> Boolean) {
            for ((call, job) in plugins.calls.value) {
                if (matches(call)) job.cancel(CancellationException("RxHttp call canceled"))
            }
        }

        internal fun cancel(call: RxHttpCall) {
            plugins.calls.value[call]?.cancel(CancellationException("RxHttp call canceled"))
        }

        internal fun register(call: RxHttpCall, job: Job) {
            plugins.calls.update { it + (call to job) }
        }

        internal fun unregister(call: RxHttpCall) {
            plugins.calls.update { it - call }
        }
    }
}
