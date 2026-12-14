package rxhttp.wrapper.cache

import io.ktor.client.HttpClient
import io.ktor.client.call.HttpClientCall
import io.ktor.client.plugins.HttpClientPlugin
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.HttpRequestPipeline
import io.ktor.http.HttpHeaders
import io.ktor.util.AttributeKey
import kotlinx.coroutines.withTimeout
import rxhttp.wrapper.http.requestOptions
import rxhttp.wrapper.http.requestOptionsKey
import kotlin.time.Duration.Companion.milliseconds

/**
 * - Author: liujingxing
 * - Date: 2026-12-14 23:04:54 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6`
 */
class RxHttpCache private constructor(
    val store: CacheStore,
    private val defaults: CacheStrategy,
    private val excludedKeys: Set<String>,
) {
    class Config {
        var directory: String? = null
        var maxSize: Long? = null
        var cacheMode: CacheMode = CacheMode.ONLY_NETWORK
        var cacheValidTime: Long = Long.MAX_VALUE
        internal val excludedKeys = mutableSetOf<String>()
        internal var store: CacheStore? = null

        // 按字段名排除查询、表单和动态 JSON 中的易变参数。
        fun excludeCacheKeys(vararg keys: String) {
            excludedKeys.addAll(keys)
        }
    }

    // 只修改本次请求的副本，不把客户端默认值写回共享构造器。
    internal fun configureRequest(original: HttpRequestBuilder, builder: HttpRequestBuilder) {
        val options = builder.requestOptions
        val strategy = options.cacheStrategy.resolve(defaults)
        // 纯网络模式跳过正文摘要与缓存键计算。
        if (strategy.cacheMode == CacheMode.ONLY_NETWORK) return
        val key = strategy.cacheKey ?: options.cacheKey ?: options.cacheKeyFactory?.invoke(excludedKeys)
            ?: builder.url.buildString()
        builder.requestOptions = options.copy(cacheStrategy = strategy, cacheKey = key, cacheKeyFactory = null)
        updateKey(original, builder)
    }

    companion object : HttpClientPlugin<Config, RxHttpCache> {
        override val key = AttributeKey<RxHttpCache>("RxHttpCache")

        // 安装时校验容量和有效期，目录与策略只属于当前客户端。
        override fun prepare(block: Config.() -> Unit): RxHttpCache {
            val config = Config().apply(block)
            val defaults = CacheStrategy(config.cacheMode, config.cacheValidTime)
            val store = config.store ?: CacheStore(
                requireNotNull(config.directory) { "RxHttpCache requires directory" },
                requireNotNull(config.maxSize) { "RxHttpCache requires maxSize" },
            )
            return RxHttpCache(store, defaults, config.excludedKeys.toSet())
        }

        // 单次调用变更地址或方法时隔离自动键。
        private fun updateKey(original: HttpRequestBuilder, builder: HttpRequestBuilder) {
            val options = builder.requestOptions
            // 显式业务键由调用方负责区分不同响应。
            if (options.cacheStrategy.cacheKey != null) return
            require(builder.body === original.body) { "Set an explicit cache key before replacing the request body" }
            val url = builder.url.buildString()
            // 保留原始键排除动态字段的逻辑。
            if (builder.method == original.method && url == original.url.buildString()) return
            builder.requestOptions = options.copy(cacheKey = "${options.cacheKey}\n${builder.method.value} $url")
        }

        // 在发送前查询缓存，缓存命中直接返回可由 Ktor 消费的响应。
        override fun install(plugin: RxHttpCache, scope: HttpClient) {
            scope.requestPipeline.intercept(HttpRequestPipeline.Before) {
                val options = context.attributes.getOrNull(requestOptionsKey) ?: return@intercept
                // 纯网络模式不要求配置磁盘目录。
                if (options.cacheStrategy.cacheMode == CacheMode.ONLY_NETWORK) return@intercept
                val base = options.cacheKey ?: context.url.buildString()
                val key = context.headers[HttpHeaders.Range]?.let { "$base\nRange: $it" } ?: base
                // 只在缓存策略要求回源时继续执行 Ktor 管线。
                suspend fun load() = plugin.store.load(options.cacheStrategy, key, context, scope) {
                    (proceed() as HttpClientCall).response
                }
                val timeout = options.timeouts.request
                // 原生 HttpStatement 也限制缓存查询与回源的总时间。
                val response = if (timeout == null) load() else withTimeout(timeout.milliseconds) { load() }
                subject = response.call
                finish()
            }
        }
    }
}
