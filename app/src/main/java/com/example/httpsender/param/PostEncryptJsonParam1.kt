package com.example.httpsender.param

import io.ktor.http.HttpMethod
import io.ktor.http.content.OutgoingContent
import rxhttp.wrapper.annotation.Param
import rxhttp.wrapper.param.AbstractBodyParam

/**
 * - Author: liujingxing
 * - Date: 2026-12-14 17:10:26 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
@Param(methodName = "postEncryptJson1")
class PostEncryptJsonParam1(url: String) : AbstractBodyParam<PostEncryptJsonParam1>(url, HttpMethod.Post) {
    // 获取当前参数对应的请求体，无正文时返回空值。
    override fun getRequestBody(): OutgoingContent? = null
    // 演示无返回值方法的转发。
    fun test() = Unit
    // 原始正文不合并键值参数，保留链式调用。
    override fun add(key: String, value: Any?) = this
}
