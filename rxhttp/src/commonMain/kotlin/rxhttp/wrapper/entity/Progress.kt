package rxhttp.wrapper.entity

import kotlin.time.TimeSource

class Progress<T> private constructor(
    val result: T?,
    val currentSize: Long,
    val totalSize: Long,
    val speed: Long,
    val isResult: Boolean,
) {
    constructor(result: T?) : this(result, 0, 0, 0, true)
    constructor(currentSize: Long, totalSize: Long, speed: Long) :
        this(null, currentSize, totalSize, speed, false)

    val fraction: Float get() = if (totalSize > 0) (currentSize.toFloat() / totalSize).coerceIn(0f, 1f) else 0f
    val progress: Int get() = (fraction * 100).toInt()

    fun calculateRemainingTime(): Long = when {
        totalSize < 0 -> -1
        totalSize <= currentSize -> 0
        speed <= 0 -> -1
        else -> (totalSize - currentSize - 1) / speed + 1
    }
}

internal class ProgressReporter(
    minPeriod: Int,
    private val callback: suspend (Long, Long, Long) -> Unit,
) {
    private val periodMillis = minPeriod.coerceAtLeast(0)
    private var lastEmission = TimeSource.Monotonic.markNow()
    private var lastSize = 0L
    private var speed = 0L
    private var hasEmitted = false

    suspend fun report(current: Long, total: Long) {
        val elapsed = lastEmission.elapsedNow().inWholeMilliseconds
        if (hasEmitted && elapsed < periodMillis && current != total) return
        if (hasEmitted && elapsed > 0) speed = ((current - lastSize).coerceAtLeast(0) * 1_000.0 / elapsed).toLong()
        hasEmitted = true
        lastEmission = TimeSource.Monotonic.markNow()
        lastSize = current
        callback(current, total, speed)
    }
}
