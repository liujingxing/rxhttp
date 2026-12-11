package com.example.httpsender.entity

import org.simpleframework.xml.Attribute
import org.simpleframework.xml.Root

/**
 * - Author: liujingxing
 * - Date: 2026-12-14 17:10:26 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
@Root(name = "route", strict = false)
class NewsXml {
    @field:Attribute var tag: String = ""
    @field:Attribute var title: String = ""
}
