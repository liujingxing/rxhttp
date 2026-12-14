package rxhttp.wrapper.parse

import io.ktor.client.call.body
import io.ktor.client.call.save
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsBytes
import io.ktor.client.statement.bodyAsText
import io.ktor.util.reflect.TypeInfo
import rxhttp.wrapper.http.requireSuccessful
import kotlin.reflect.KClass
import kotlin.reflect.KType

/**
 * - Author: liujingxing
 * - Date: 2026-12-14 14:04:41 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
open class SmartParser<T>(type: KType) : Parser<T> {
    private val target = TypeInfo(type.classifier as KClass<*>, kotlinType = type)

    // 先检查 HTTP 状态，再按目标类型读取正文或交给客户端转换。
    @Suppress("UNCHECKED_CAST")
    override suspend fun onParse(response: HttpResponse): T {
        response.requireSuccessful()
        // 直接读取原始数据，返回 HttpResponse 时保存正文供请求结束后使用。
        return when (target.type) {
            ByteArray::class -> response.bodyAsBytes() as T
            HttpResponse::class -> response.call.save().response as T
            Unit::class -> Unit as T
            String::class -> response.bodyAsText() as T
            else -> response.body(target)
        }
    }
}
