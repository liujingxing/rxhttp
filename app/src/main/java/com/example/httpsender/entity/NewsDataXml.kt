package com.example.httpsender.entity

import org.simpleframework.xml.Attribute
import org.simpleframework.xml.ElementList
import org.simpleframework.xml.Root

/**
 * - Author: liujingxing
 * - Date: 2026-12-14 17:10:26 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
@Root(name = "body", strict = false)
class NewsDataXml {
    @field:Attribute var copyright: String = ""

    @field:ElementList(required = true, inline = true, entry = "route")
    var newsXmls: List<NewsXml> = ArrayList()
}
