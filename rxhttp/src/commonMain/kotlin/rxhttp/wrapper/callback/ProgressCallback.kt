package rxhttp.wrapper.callback

/**
 * - Author: liujingxing
 * - Date: 2026-12-11 18:04:21 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
fun interface ProgressCallback {
    // 传递当前字节数、总长和速度。
    fun onProgress(currentSize: Long, totalSize: Long, speed: Long)
}
