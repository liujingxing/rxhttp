package rxhttp.wrapper.cache

/**
 * - Author: liujingxing
 * - Date: 2026-12-11 18:04:21 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
class CacheStrategy internal constructor() {
    private var mode: CacheMode? = null
    private var validTime: Long? = null
    var cacheKey: String? = null

    // 未选客户端时保留自动键生成能力，明确禁用缓存时跳过。
    internal val needsKey get() = cacheKey == null && mode != CacheMode.ONLY_NETWORK

    // 未指定时保留对客户端默认值的继承，显式 ONLY_NETWORK 也能覆盖插件设置。
    var cacheMode: CacheMode
        get() = mode ?: CacheMode.ONLY_NETWORK
        set(value) { mode = value }

    var cacheValidTime: Long
        get() = validTime ?: Long.MAX_VALUE
        set(value) {
            require(value > 0) { "validTime > 0 required but it was $value" }
            validTime = value
        }

    // 创建已指定模式和时限的缓存策略。
    @kotlin.jvm.JvmOverloads
    constructor(cacheMode: CacheMode, cacheValidTime: Long = Long.MAX_VALUE) : this() {
        this.cacheMode = cacheMode
        this.cacheValidTime = cacheValidTime
    }

    // 复制请求时保留未指定字段，允许同一快照交给不同客户端。
    constructor(strategy: CacheStrategy) : this() {
        mode = strategy.mode
        validTime = strategy.validTime
        cacheKey = strategy.cacheKey
    }

    // 分别合并模式和有效期，避免一项覆盖清除另一项的客户端默认值。
    internal fun resolve(defaults: CacheStrategy): CacheStrategy =
        CacheStrategy(mode ?: defaults.cacheMode, validTime ?: defaults.cacheValidTime).also { it.cacheKey = cacheKey }
}
