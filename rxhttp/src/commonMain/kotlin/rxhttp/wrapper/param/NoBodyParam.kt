package rxhttp.wrapper.param

import io.ktor.http.HttpMethod
import io.ktor.http.content.OutgoingContent

/**
 * - Author: liujingxing
 * - Date: 2026-12-11 18:04:21 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
open class NoBodyParam(url: String, method: HttpMethod) : Param<NoBodyParam>(url, method) {
    // 按当前参数类型接收字段并保留链式调用。
    override fun add(key: String, value: Any?): NoBodyParam = addQuery(key, value)
    // 追加已编码字段以避免重复转义。
    fun addEncoded(key: String, value: Any?): NoBodyParam = addEncodedQuery(key, value)
    // 批量追加已完成编码的参数。
    fun addAllEncoded(map: Map<String, *>): NoBodyParam = addAllEncodedQuery(map)
    // 获取当前参数对应的请求体，无正文时返回空值。
    final override fun getRequestBody(): OutgoingContent? = null
}
