package rxhttp.wrapper.param

import rxhttp.wrapper.cache.CacheMode
import rxhttp.wrapper.cache.CacheStrategy

interface ICache<P : Param<P>> {
    fun setCacheKey(cacheKey: String?): P
    fun setCacheValidTime(cacheTime: Long): P
    fun setCacheMode(cacheMode: CacheMode?): P
    fun getCacheStrategy(): CacheStrategy
    fun getCacheKey(): String?
    fun getCacheValidTime(): Long
    fun getCacheMode(): CacheMode?
}
