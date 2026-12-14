package rxhttp.wrapper.parse

import io.ktor.client.call.save
import io.ktor.client.statement.HttpResponse
import io.ktor.http.HttpStatusCode
import io.ktor.http.isSuccess
import rxhttp.wrapper.entity.RxHttpResponse

/**
 * - Author: liujingxing
 * - Date: 2026-12-11 18:04:21 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
internal class RxHttpResponseParser<T>(val parser: Parser<T>) : Parser<RxHttpResponse<T?>> {
    // 消费响应并按目标类型返回解析结果。
    override suspend fun onParse(response: HttpResponse): RxHttpResponse<T?> {
        // 无正文的成功状态跳过业务解析。
        if (response.status.value == 204 || response.status.value == 205) return RxHttpResponse.success(null, response)
        // 304 不按声明长度读取实体。
        if (response.status == HttpStatusCode.NotModified) return RxHttpResponse.error(response, ByteArray(0))
        val saved = response.call.save().response
        // 失败响应保留错误正文供调用方查询。
        if (!saved.status.isSuccess()) return RxHttpResponse.error(saved)
        return RxHttpResponse.success(parser.onParse(saved), saved)
    }
}
