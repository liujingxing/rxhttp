package rxhttp.wrapper.utils

import java.util.concurrent.LinkedBlockingQueue

/**
 * User: ljx
 * Date: 2024/6/16
 * Time: 16:21
 */
class Speeder(
    private var lastLength: Long,
    private var lastTime: Long,
) {

    private var lastSpeed: Long? = null
    //缓存近5秒内每秒的速速，回调时，取平均值，避免抖动过大
    private val queue = LinkedBlockingQueue<Long>(5)

    // 根据采样窗口更新传输速度。
    fun updateSpeed(currentLength: Long, currentTime: Long, complete: Boolean = false): Long {
        var diff = currentTime - lastTime
        //速度最小更新周期为1s，第一次跟最后一次不受时长限制
        if (diff >= 1000 || complete || queue.isEmpty()) {
            // 时间窗口为零时避免除零。
            if (diff == 0L) diff = 1L
            val speed = (currentLength - lastLength) * 1000 / diff
            // 窗口已满时先淘汰最旧样本，再纳入本次测量。
            while (!queue.offer(speed)) {
                queue.poll()
            }
            lastSpeed = null
            lastLength = currentLength
            lastTime = currentTime
        }
        return averageSpeed()
    }

    // 计算时间窗口内的平均传输速度。
    private fun averageSpeed() = lastSpeed ?: queue.average().toLong().also { lastSpeed = it }
}