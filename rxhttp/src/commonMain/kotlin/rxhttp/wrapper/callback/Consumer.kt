package rxhttp.wrapper.callback

/**
 * - Author: liujingxing
 * - Date: 2026-12-11 18:04:21 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
fun interface Consumer<T> {
    // 将单个值交给回调处理。
    fun accept(value: T)
}
