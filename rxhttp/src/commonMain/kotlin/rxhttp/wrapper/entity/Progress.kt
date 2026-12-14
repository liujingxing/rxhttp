package rxhttp.wrapper.entity

import kotlin.time.TimeSource

/**
 * - Author: liujingxing
 * - Date: 2026-12-11 18:04:21 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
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

    // 未知总长不估算比例，已知比例限制在有效区间。
    val fraction: Float get() = if (totalSize > 0) (currentSize.toFloat() / totalSize).coerceIn(0f, 1f) else 0f
    val progress: Int get() = (fraction * 100).toInt()

    // 依据剩余字节和速度估算耗时，信息不足时返回未知值。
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

    // 按采样间隔计算速度并交付最终进度。
    suspend fun report(current: Long, total: Long) {
        val elapsed = lastEmission.elapsedNow().inWholeMilliseconds
        // 节流期间仍应交付最终进度。
        if (hasEmitted && elapsed < periodMillis && current != total) return
        // 两次采样之间存在时间差才能计算速度。
        if (hasEmitted && elapsed > 0) speed = ((current - lastSize).coerceAtLeast(0) * 1_000.0 / elapsed).toLong()
        hasEmitted = true
        lastEmission = TimeSource.Monotonic.markNow()
        lastSize = current
        callback(current, total, speed)
    }
}
