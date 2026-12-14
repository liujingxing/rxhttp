package rxhttp.wrapper.http

/**
 * - Author: liujingxing
 * - Date: 2026-12-11 18:04:21 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */

// 按响应声明的字符集还原正文。
internal actual fun decodeText(bytes: ByteArray, charset: String?): String =
    // 缺省使用 UTF-8，显式字符集交给 JVM。
    if (charset == null) bytes.decodeToString() else bytes.toString(charset(charset))
