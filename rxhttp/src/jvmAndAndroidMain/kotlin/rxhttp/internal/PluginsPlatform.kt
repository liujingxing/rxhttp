package rxhttp.internal

import rxhttp.RxHttpPlugins
import rxhttp.wrapper.cache.CacheMode
import java.io.File

actual abstract class RxHttpPluginsPlatform actual constructor() {
    protected actual abstract fun configureCache(
        directory: String,
        maxSize: Long,
        mode: CacheMode,
        validTime: Long,
    ): RxHttpPlugins

    @JvmOverloads
    fun setCache(directory: File, maxSize: Long, mode: CacheMode = CacheMode.ONLY_NETWORK,
                 cacheValidTime: Long = Long.MAX_VALUE): RxHttpPlugins =
        configureCache(directory.path, maxSize, mode, cacheValidTime)

    fun setCache(directory: File, maxSize: Long, cacheValidTime: Long): RxHttpPlugins =
        configureCache(directory.path, maxSize, CacheMode.ONLY_NETWORK, cacheValidTime)
}
