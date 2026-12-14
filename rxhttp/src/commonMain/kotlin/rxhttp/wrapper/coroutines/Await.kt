package rxhttp.wrapper.coroutines

/**
 * - Author: liujingxing
 * - Date: 2026-12-11 18:04:21 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
fun interface Await<T> {
    // 挂起等待一次调用的解析结果。
    suspend fun await(): T
}
