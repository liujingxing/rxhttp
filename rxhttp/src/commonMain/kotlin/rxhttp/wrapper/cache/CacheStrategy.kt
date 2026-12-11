package rxhttp.wrapper.cache

open class CacheStrategy {
    private var key: String? = null
    private var mode: CacheMode?
    private var validTime = Long.MAX_VALUE

    constructor(cacheStrategy: CacheStrategy) {
        key = cacheStrategy.key
        mode = cacheStrategy.mode
        cacheValidTime = cacheStrategy.validTime
    }

    constructor(cacheMode: CacheMode?) {
        mode = cacheMode
    }

    constructor(cacheMode: CacheMode?, cacheValidTime: Long) {
        mode = cacheMode
        this.cacheValidTime = cacheValidTime
    }

    open var cacheKey: String?
        get() = key
        set(value) { key = value }

    open var cacheMode: CacheMode?
        get() = mode
        set(value) { mode = value }

    open var cacheValidTime: Long
        get() = validTime
        set(value) {
            require(value > 0) { "validTime > 0 required but it was $value" }
            validTime = value
        }
}
