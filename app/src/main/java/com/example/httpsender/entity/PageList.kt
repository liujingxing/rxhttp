package com.example.httpsender.entity

/**
 * - Author: liujingxing
 * - Date: 2026-12-14 17:10:26 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
class PageList<T> {
    var curPage = 0
    var pageCount = 0
    var total = 0
    var datas: List<T> = emptyList()
}
