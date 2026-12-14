package rxhttp.wrapper.utils

import io.ktor.client.plugins.logging.Logger

/**
 * - Author: liujingxing
 * - Date: 2026-12-11 18:04:21 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */

private const val MAX_LOG_BYTES = 3 * 1024

internal data class DebugOptions(
    val segmentPrint: Boolean = false,
    val indentSpaces: Int = -1,
    val logger: Logger? = null,
)

internal enum class LogLevel { DEBUG, INFO, ERROR, VERBOSE }

// 将公共日志级别和文本交给平台输出。
internal expect fun writePlatformLog(options: DebugOptions, priority: LogLevel, text: String)

// 在 UTF-8 字符边界切分受限长度的日志。
internal fun forEachLogPart(
    text: String,
    segmentPrint: Boolean,
    priority: LogLevel,
    emit: (LogLevel, String) -> Unit,
) {
    var start = 0
    var position = 0
    var byteCount = 0
    var segment = 0
    while (position < text.length) {
        val character = text[position]
        val surrogatePair = character.isHighSurrogate() &&
            position + 1 < text.length && text[position + 1].isLowSurrogate()
        // 按 Unicode 码点计算 UTF-8 占用。
        val bytes = when {
            surrogatePair -> 4
            character.code <= 0x7f -> 1
            character.code <= 0x7ff -> 2
            else -> 3
        }
        // 在下一个字符超限前结束当前片段。
        if (byteCount + bytes > MAX_LOG_BYTES) {
            emit(priority, text.substring(start, position))
            // 禁用分段时只输出首段。
            if (!segmentPrint) return
            segment++
            emit(LogLevel.VERBOSE, "<---------------------------------- Segment $segment ---------------------------------->")
            start = position
            byteCount = 0
        }
        byteCount += bytes
        // 代理对必须作为一个字符移动。
        position += if (surrogatePair) 2 else 1
    }
    // 末尾没有剩余字符时不输出空段。
    if (start < text.length) emit(priority, text.substring(start))
}
