package rxhttp.wrapper.http

import io.ktor.utils.io.charsets.Charset
import io.ktor.utils.io.charsets.decode
import kotlinx.io.Buffer

/**
 * - Author: liujingxing
 * - Date: 2026-12-11 18:04:21 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */

// 按响应声明的字符集还原正文。
internal actual fun decodeText(bytes: ByteArray, charset: String?): String =
    // 无字符集声明时按 UTF-8 读取。
    if (charset == null) bytes.decodeToString() else Charset.forName(charset).newDecoder().decode(Buffer().apply { write(bytes) })
