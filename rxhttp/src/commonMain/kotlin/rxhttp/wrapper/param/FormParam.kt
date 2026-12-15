package rxhttp.wrapper.param

import io.ktor.client.request.forms.MultiPartFormDataContent
import io.ktor.client.request.forms.formData
import io.ktor.http.ContentType
import io.ktor.http.HttpMethod
import io.ktor.http.Url
import io.ktor.http.content.OutgoingContent
import io.ktor.http.content.PartData
import io.ktor.http.content.TextContent
import io.ktor.http.decodeURLQueryComponent
import io.ktor.http.encodeURLParameter
import rxhttp.wrapper.cache.CacheMode
import rxhttp.wrapper.entity.KeyValuePair

/**
 * - Author: liujingxing
 * - Date: 2026-12-11 18:04:21 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
open class FormParam(url: String, method: HttpMethod) : AbstractBodyParam<FormParam>(url, method), IPart<FormParam> {
    val bodyParam = mutableListOf<KeyValuePair>()
    val partList = mutableListOf<PartData>()
    var multiType: ContentType? = null
        private set

    // 按当前参数类型接收字段并保留链式调用。
    override fun add(key: String, value: Any?): FormParam = apply {
        // 忽略没有内容的表单字段。
        if (value != null) bodyParam.add(KeyValuePair(key, value))
    }

    // 追加已编码字段以避免重复转义。
    fun addEncoded(key: String, value: Any?): FormParam = apply {
        // 已编码字段同样忽略空值。
        if (value != null) bodyParam.add(KeyValuePair(key, value, true))
    }

    // 批量追加已完成编码的参数。
    fun addAllEncoded(map: Map<String, *>): FormParam = apply {
        map.forEach { (key, value) -> addEncoded(key, value) }
    }

    // 清理匹配的表单字段。
    fun removeAllBody(key: String): FormParam = apply { bodyParam.removeAll { it.key == key } }
    // 清理匹配的表单字段。
    fun removeAllBody(): FormParam = apply { bodyParam.clear() }
    // 替换同名字段并保持其他参数。
    fun set(key: String, value: Any?): FormParam = removeAllBody(key).add(key, value)
    // 用已编码值替换同名字段。
    fun setEncoded(key: String, value: Any?): FormParam = removeAllBody(key).addEncoded(key, value)
    // 指定分片请求的媒体子类型。
    fun setMultiType(type: ContentType?): FormParam = apply { multiType = type }
    // 判断是否需要以分片形式发送。
    fun isMultipart(): Boolean = multiType != null
    // 将独立分片加入上传表单。
    final override fun addPart(part: PartData): FormParam = apply {
        partList.add(part)
        // 未指定子类型时文件分片采用表单格式。
        if (multiType == null) multiType = ContentType.MultiPart.FormData
    }

    // 获取当前参数对应的请求体，无正文时返回空值。
    override fun getRequestBody(): OutgoingContent {
        val type = multiType
        // 分片表单与普通表单使用不同的编码器。
        if (type != null) {
            val fields = formData {
                for ((key, value, encoded) in bodyParam) {
                    append(
                        // 分片字段名需要恢复成原始文本。
                        if (encoded) key.decodeURLQueryComponent(plusIsSpace = true) else key,
                        // 避免分片字段值重复转义。
                        if (encoded) value.toString().decodeURLQueryComponent(plusIsSpace = true) else value.toString(),
                    )
                }
            }
            val body = MultiPartFormDataContent(fields + partList)
            // 自定义子类型需要替换默认媒体类型。
            return if (type == ContentType.MultiPart.FormData) body else MultiPartFormDataContent(
                fields + partList, body.boundary, type.withParameter("boundary", body.boundary),
            )
        }
        val form = bodyParam.joinToString("&") { (key, value, encoded) ->
            // 已编码的键值保持原始转义。
            if (encoded) "$key=$value"
            else "${key.encodeURLParameter(spaceToPlus = false)}=${value.toString().encodeURLParameter(spaceToPlus = false)}"
        }
        return TextContent(form, ContentType.Application.FormUrlEncoded)
    }

    // 排除动态字段后生成请求缓存键。
    override fun cacheKeyFactory(url: Url): (Set<String>) -> String {
        // 分片可能是不可重复读取的流，不能仅凭普通字段生成上传缓存键。
        if (isMultipart()) {
            val message = "Set an explicit cache key for multipart bodies with setCacheKey()"
            // 显式启用缓存时立即拒绝，继承策略时等客户端决定是否调用工厂。
            check(cacheMode == CacheMode.ONLY_NETWORK) { message }
            return { error(message) }
        }
        val snapshot = bodyParam.toList()
        val key = queryCacheKey(url) { excluded -> snapshot.filterNot { it.key in excluded } }
        return { excluded -> "form ${key(excluded)}" }
    }
}
