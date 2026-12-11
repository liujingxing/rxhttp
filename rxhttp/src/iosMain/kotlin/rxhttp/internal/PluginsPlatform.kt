package rxhttp.internal

import rxhttp.RxHttpPlugins
import rxhttp.wrapper.cache.CacheMode

actual abstract class RxHttpPluginsPlatform actual constructor() {
    protected actual abstract fun configureCache(
        directory: String,
        maxSize: Long,
        mode: CacheMode,
        validTime: Long,
    ): RxHttpPlugins
}
