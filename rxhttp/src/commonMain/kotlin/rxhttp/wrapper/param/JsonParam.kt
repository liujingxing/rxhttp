package rxhttp.wrapper.param

import io.ktor.http.HttpMethod
import io.ktor.http.Url
import io.ktor.http.content.ByteArrayContent
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import rxhttp.internal.jsonFields
import rxhttp.internal.jsonString
import rxhttp.wrapper.entity.KeyValuePair

/**
 * - Author: liujingxing
 * - Date: 2026-12-11 18:04:21 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
open class JsonParam(url: String, method: HttpMethod) : AbstractBodyParam<JsonParam>(url, method) {
    val bodyParam = linkedMapOf<String, Any?>()

    // 按当前参数类型接收字段并保留链式调用。
    override fun add(key: String, value: Any?): JsonParam = apply { bodyParam[key] = value }
    // 批量合并输入中的有效字段。
    fun addAll(json: String): JsonParam = addAll(Json.parseToJsonElement(json) as JsonObject)
    // 批量合并输入中的有效字段。
    fun addAll(json: JsonObject): JsonParam = addAll(json.toMap())
    // 将 JSON 片段作为结构化节点加入正文。
    fun addJsonElement(key: String, json: String): JsonParam = add(key, Json.parseToJsonElement(json))
    // 未添加字段时发送空正文，否则保存快照供 Ktor 编码。
    override fun getRequestBody(): Any = if (bodyParam.isEmpty()) emptyBody() else jsonFields(bodyParam)
    // 排除动态字段后生成请求缓存键。
    override fun cacheKeyFactory(url: Url): (Set<String>) -> String {
        val snapshot = bodyParam.toMap()
        return queryCacheKey(url) { excluded ->
            listOf(KeyValuePair("json", jsonString(snapshot.filterKeys { it !in excluded })))
        }
    }
}

// 为无内容的请求提供空正文。
@kotlin.jvm.JvmSynthetic
internal fun emptyBody(): ByteArrayContent = ByteArrayContent(ByteArray(0))
