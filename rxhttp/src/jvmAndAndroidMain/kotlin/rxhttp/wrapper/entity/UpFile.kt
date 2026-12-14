package rxhttp.wrapper.entity

import java.io.File
import kotlin.jvm.JvmOverloads

/**
 * - Author: liujingxing
 * - Date: 2026-12-11 18:04:21 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
class UpFile @JvmOverloads constructor(
    val key: String,
    val file: File,
    val filename: String? = file.name,
    val skipSize: Long = 0,
) {
    // 将路径转换为文件，沿用文件名和默认上传偏移。
    constructor(key: String, path: String) : this(key, File(path))
}
