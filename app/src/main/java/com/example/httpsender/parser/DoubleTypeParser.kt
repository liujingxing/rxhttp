package com.example.httpsender.parser

import android.util.Pair
import com.example.httpsender.entity.Response
import rxhttp.wrapper.entity.ParameterizedTypeImpl
import rxhttp.wrapper.exception.ParseException
import rxhttp.wrapper.parse.TypeParser
import rxhttp.wrapper.utils.convertTo
import java.lang.reflect.Type

/**
 * - Author: liujingxing
 * - Date: 2026-12-14 17:10:26 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
open class DoubleTypeParser<F, S> : TypeParser<Pair<F, S>> {
    // 支持从匿名子类推导实际类型。
    protected constructor() : super()
    // 按顺序绑定两个解析类型。
    constructor(first: Type, second: Type) : super(first, second)

    // 解析包含两个类型的业务响应。
    override fun onParse(response: okhttp3.Response): Pair<F, S> {
        val type = ParameterizedTypeImpl.getParameterized(Pair::class.java, *types)
        val result = response.convertTo<Response<Pair<F, S>>>(Response::class, type)
        val value = result.data
        // 业务失败或结果为空时抛出解析异常。
        if (result.code != 0 || value == null) {
            throw ParseException(result.code.toString(), result.msg, response)
        }
        return value
    }
}
