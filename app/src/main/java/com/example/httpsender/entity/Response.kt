package com.example.httpsender.entity

/**
 * - Author: liujingxing
 * - Date: 2026-12-14 17:10:26 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
class Response<T> {
    var errorCode = 0
    var errorMsg: String? = null
    var data: T? = null
    val code get() = errorCode
    val msg get() = errorMsg
}
