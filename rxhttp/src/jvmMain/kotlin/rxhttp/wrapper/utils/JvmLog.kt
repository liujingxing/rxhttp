package rxhttp.wrapper.utils

/**
 * - Author: liujingxing
 * - Date: 2026-12-11 18:04:21 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */

// 将公共日志级别和文本交给平台输出。
internal actual fun writePlatformLog(options: DebugOptions, priority: LogLevel, text: String) {
    println("RxHttp: $text")
}
