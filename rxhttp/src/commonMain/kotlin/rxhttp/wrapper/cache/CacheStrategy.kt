package rxhttp.wrapper.cache

enum class CacheMode {
    ONLY_NETWORK,
    ONLY_CACHE,
    NETWORK_SUCCESS_WRITE_CACHE,
    READ_CACHE_FAILED_REQUEST_NETWORK,
    REQUEST_NETWORK_FAILED_READ_CACHE,
}

class CacheStrategy @kotlin.jvm.JvmOverloads constructor(
    var cacheMode: CacheMode,
    cacheValidTime: Long = Long.MAX_VALUE,
) {
    var cacheKey: String? = null

    var cacheValidTime: Long = cacheValidTime
        set(value) {
            require(value > 0) { "validTime > 0 required but it was $value" }
            field = value
        }

    init {
        require(cacheValidTime > 0) { "validTime > 0 required but it was $cacheValidTime" }
    }

    constructor(strategy: CacheStrategy) : this(strategy.cacheMode, strategy.cacheValidTime) {
        cacheKey = strategy.cacheKey
    }
}
