package com.example.httpsender.entity

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.setValue

/**
 * - Author: liujingxing
 * - Date: 2026-12-14 17:10:26 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
class DownloadTask(val url: String) {
    lateinit var localPath: String
    var progress by mutableFloatStateOf(0f)
    var currentSize by mutableLongStateOf(0L)
    var totalSize by mutableLongStateOf(0L)
    var speed by mutableLongStateOf(0L)
    var remainingTime by mutableLongStateOf(0L)
    var state by mutableIntStateOf(0)

    // 根据任务地址判等。
    override fun equals(other: Any?) = other is DownloadTask && url == other.url
    // 使用任务地址计算哈希值。
    override fun hashCode() = url.hashCode()
}
