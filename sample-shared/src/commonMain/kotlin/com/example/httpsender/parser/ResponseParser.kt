package com.example.httpsender.parser

import com.example.httpsender.entity.Response
import com.example.httpsender.entity.ResponseError
import io.ktor.client.call.save
import io.ktor.client.statement.HttpResponse
import io.ktor.http.isSuccess
import io.ktor.serialization.ContentConvertException
import rxhttp.wrapper.annotation.Parser as ParserAnnotation
import rxhttp.wrapper.exception.ParseException
import rxhttp.wrapper.parse.Parser
import rxhttp.wrapper.parse.SmartParser
import kotlin.reflect.KType
import kotlin.reflect.typeOf

/**
 * - Author: liujingxing
 * - Date: 2026-12-14 14:04:41 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
@ParserAnnotation(name = "Response")
class ResponseParser<T> @PublishedApi internal constructor(private val type: KType) : Parser<T> {
    private val parser = SmartParser<Response<T>>(type)

    // 正常响应由当前客户端直接反序列化为 Response<T>。
    @Suppress("UNCHECKED_CAST")
    override suspend fun onParse(response: HttpResponse): T {
        val result = readResponse(response)
        // 只有业务成功时才返回数据，字符串缺失时允许使用消息。
        if (result.errorCode == 0) {
            result.data?.let { return it }
            if (type.arguments.single().type?.classifier == String::class && result.errorMsg != null) {
                return result.errorMsg as T
            }
        }
        throw ParseException(result.errorCode.toString(), result.errorMsg, response)
    }

    // 缓冲成功响应，遇到不兼容的 data 时才能重新读取业务错误。
    private suspend fun readResponse(response: HttpResponse): Response<T> {
        // HTTP 异常和无正文的 304 由 SmartParser 统一处理。
        if (!response.status.isSuccess()) return parser.onParse(response)
        val saved = response.call.save().response
        return try {
            parser.onParse(saved)
        } catch (failure: ContentConvertException) {
            val error = try {
                errorParser.onParse(saved)
            } catch (_: ContentConvertException) {
                throw failure
            }
            // 成功响应的类型错误保留原始转换异常。
            if (error.errorCode == 0) throw failure
            throw ParseException(error.errorCode.toString(), error.errorMsg, response)
        }
    }

    companion object {
        // 在业务层保留完整响应类型，调用方只需指定数据类型。
        inline fun <reified T> create(): ResponseParser<T> = ResponseParser(typeOf<Response<T>>())

        private val errorParser = SmartParser<ResponseError>(typeOf<ResponseError>())
    }
}
