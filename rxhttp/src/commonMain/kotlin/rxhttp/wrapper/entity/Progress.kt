package rxhttp.wrapper.entity

open class Progress<T>(
    currentSize: Long,
    totalSize: Long,
    speed: Long,
) {
    private val currentBytes = currentSize
    private val totalBytes = totalSize
    private val bytesPerSecond = speed
    private var response: T? = null

    constructor(result: T?) : this(0, 0, 0) {
        response = result
    }

    open val result: T? get() = response
    open val currentSize: Long get() = currentBytes
    open val totalSize: Long get() = totalBytes
    open val speed: Long get() = bytesPerSecond

    open fun calculateRemainingTime(): Long {
        if (totalBytes == -1L) return -1
        val remainingSize = totalBytes - currentBytes
        if (remainingSize == 0L) return 0
        if (bytesPerSecond == 0L) return -1
        var remainingTime = remainingSize / bytesPerSecond
        if (remainingSize % bytesPerSecond > 0) remainingTime++
        return remainingTime
    }

    open val progress: Int get() = (fraction * 100).toInt()

    open val fraction: Float
        get() {
            if (totalBytes == -1L) return 0f
            require(totalBytes >= 0) { "totalSize must be greater than 0, but it was $totalBytes" }
            require(currentBytes <= totalBytes) {
                "totalSize can't be greater than totalSize, currentSize=$currentBytes totalSize=$totalBytes"
            }
            return currentBytes * 1.0f / totalBytes
        }

    override fun toString(): String =
        "Progress{fraction=$fraction, currentSize=$currentBytes, totalSize=$totalBytes, speed=$bytesPerSecond}"
}
