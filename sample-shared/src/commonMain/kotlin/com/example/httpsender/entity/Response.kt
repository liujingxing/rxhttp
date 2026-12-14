package com.example.httpsender.entity

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonIgnoreUnknownKeys

/**
 * - Author: liujingxing
 * - Date: 2026-12-14 17:10:26 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
@OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)
@JsonIgnoreUnknownKeys
@Serializable
data class Response<T>(
    val errorCode: Int = 0,
    val errorMsg: String? = null,
    val data: T? = null,
)

// 接口失败时仅解析错误信息，忽略与成功模型不兼容的 data。
@OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)
@JsonIgnoreUnknownKeys
@Serializable
internal data class ResponseError(val errorCode: Int = 0, val errorMsg: String? = null)
