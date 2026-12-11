package rxhttp.wrapper.callback

fun interface ProgressCallback {
    fun onProgress(currentSize: Long, totalSize: Long, speed: Long)
}
