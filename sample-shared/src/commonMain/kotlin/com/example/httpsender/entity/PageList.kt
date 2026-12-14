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
class PageList<T> {
    var curPage: Int = 0
    var pageCount: Int = 0
    var total: Int = 0
    var datas: List<T>? = null
}
