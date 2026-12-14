package rxhttp.wrapper.param

import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.Url
import io.ktor.http.content.OutgoingContent
import io.ktor.util.reflect.TypeInfo
import io.ktor.util.reflect.typeInfo
import io.ktor.util.sha1
import io.ktor.utils.io.ByteReadChannel
import kotlinx.io.Source
import rxhttp.internal.jsonString
import rxhttp.wrapper.cache.CacheMode

/**
 * - Author: liujingxing
 * - Date: 2026-12-11 18:04:21 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
class BodyParam(url: String, method: HttpMethod) : AbstractBodyParam<BodyParam>(url, method) {
    private var body: Any? = null
    private lateinit var type: TypeInfo

    // 在泛型擦除前保存完整类型，供 Ktor 序列化集合和模型。
    inline fun <reified T : Any> setBody(value: T): BodyParam = setBody(value, typeInfo<T>())

    // 动态调用方也可以显式传递类型。
    fun setBody(value: Any, type: TypeInfo): BodyParam = apply {
        body = value
        this.type = type
    }

    // 返回原始对象，发送前不预先编码。
    override fun getRequestBody(): Any = checkNotNull(body) { "Call setBody before sending this request" }

    // 读取设置正文时保存的类型。
    protected override fun bodyType(value: Any): TypeInfo = type

    // 缓存查询在发送前执行，流式正文不能为了生成键提前读取。
    override fun cacheKeyFactory(url: Url): (Set<String>) -> String {
        val urlKey = super.cacheKeyFactory(url)
        val value = getRequestBody()
        val mediaType = getHeader(HttpHeaders.ContentType) ?: (value as? OutgoingContent)?.contentType ?: ""
        val methodName = method.value
        val bodyType = type.kotlinType
        // 已显式启用缓存的流式请求在构建时即提示缺少键。
        val streaming = value is ByteReadChannel || value is Source ||
            (value is OutgoingContent && value !is OutgoingContent.ByteArrayContent && value !is OutgoingContent.NoContent)
        val message = "Set an explicit cache key for streaming bodies with setCacheKey()"
        check(!streaming || cacheMode == CacheMode.ONLY_NETWORK) { message }
        return { excluded ->
            // 只有客户端启用缓存才读取可重复使用的正文并计算摘要。
            check(!streaming) { message }
            val bytes = when (value) {
                is OutgoingContent.ByteArrayContent -> value.bytes()
                is OutgoingContent.NoContent -> byteArrayOf()
                is ByteArray -> value
                is String -> value.encodeToByteArray()
                else -> jsonString(value, bodyType).encodeToByteArray()
            }
            "$methodName ${urlKey(excluded)}\n$mediaType\n${sha1(bytes).toHexString()}"
        }
    }

    // 原始正文不合并键值参数，保留链式调用。
    override fun add(key: String, value: Any?) = this
}
