package com.example.httpsender.param

import io.ktor.http.HttpMethod
import rxhttp.wrapper.annotation.Param
import rxhttp.wrapper.param.FormParam

/**
 * - Author: liujingxing
 * - Date: 2026-12-14 17:10:26 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
@Param(methodName = "postEncryptForm")
class PostEncryptFormParam(url: String, method: HttpMethod) : FormParam(url, method) {
    // 省略请求方法时使用 POST。
    constructor(url: String) : this(url, HttpMethod.Post)

    // 演示字符串参数的链式转发。
    fun test1(s: String) = this
    // 演示数值参数的链式转发。
    fun test2(a: Long, b: Float) = this
    // 验证生成方法返回数值。
    fun add(a: Int, b: Int) = a + b
}
