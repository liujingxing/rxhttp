package com.example.httpsender.param

import okhttp3.RequestBody
import rxhttp.wrapper.annotation.Param
import rxhttp.wrapper.param.AbstractBodyParam
import rxhttp.wrapper.param.Method

/**
 * - Author: liujingxing
 * - Date: 2026-12-14 17:10:26 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
@Param(methodName = "postEncryptJson1")
class PostEncryptJsonParam1(url: String) : AbstractBodyParam<PostEncryptJsonParam1>(url, Method.POST) {
    // 正文构造仅为占位，当前返回空。
    override fun getRequestBody(): RequestBody? = null
    // 演示无返回值方法的转发。
    fun test() = Unit
    // 占位实现忽略附加参数。
    override fun add(key: String?, value: Any?) = this
}
