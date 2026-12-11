package rxhttp.internal

import rxhttp.RxHttpPlugins
import rxhttp.wrapper.cache.CacheMode

expect abstract class RxHttpPluginsPlatform() {
    protected abstract fun configureCache(directory: String, maxSize: Long, mode: CacheMode, validTime: Long): RxHttpPlugins
}
