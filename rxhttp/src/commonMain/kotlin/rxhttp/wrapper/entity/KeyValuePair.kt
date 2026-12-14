package rxhttp.wrapper.entity

import kotlin.jvm.JvmOverloads

/**
 * - Author: liujingxing
 * - Date: 2026-12-11 18:04:21 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
data class KeyValuePair @JvmOverloads constructor(
    val key: String,
    val value: Any?,
    val isEncoded: Boolean = false,
)
