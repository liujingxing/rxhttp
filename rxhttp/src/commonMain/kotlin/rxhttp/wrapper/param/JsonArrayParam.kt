package rxhttp.wrapper.param

import io.ktor.http.HttpMethod
import io.ktor.http.Url
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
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
open class JsonArrayParam(url: String, method: HttpMethod) : AbstractBodyParam<JsonArrayParam>(url, method) {
    val bodyParam = mutableListOf<Any?>()

    // 按当前参数类型接收字段并保留链式调用。
    fun add(value: Any?): JsonArrayParam = apply { bodyParam.add(value) }
    // 按当前参数类型接收字段并保留链式调用。
    override fun add(key: String, value: Any?): JsonArrayParam = add(mapOf(key to value))

    // 批量合并输入中的有效字段。
    fun addAll(json: String): JsonArrayParam = when (val parsed = Json.parseToJsonElement(json)) {
        is JsonObject -> addAll(parsed)
        is JsonArray -> addAll(parsed)
        else -> throw IllegalArgumentException("Expected a JSON object or array")
    }

    // 批量合并输入中的有效字段。
    fun addAll(json: JsonObject): JsonArrayParam = addAll(json.toMap())
    // 批量合并输入中的有效字段。
    fun addAll(json: JsonArray): JsonArrayParam = addAll(json.toList())
    // 批量合并输入中的有效字段。
    fun addAll(list: List<*>): JsonArrayParam = apply { bodyParam.addAll(list) }
    // 将 JSON 片段作为结构化节点加入正文。
    fun addJsonElement(json: String): JsonArrayParam = add(Json.parseToJsonElement(json))
    // 将 JSON 片段作为结构化节点加入正文。
    fun addJsonElement(key: String, json: String): JsonArrayParam = add(key, Json.parseToJsonElement(json))
    // 未添加字段时发送空正文，否则保存快照供 Ktor 编码。
    override fun getRequestBody(): Any = if (bodyParam.isEmpty()) emptyBody() else jsonFields(bodyParam)
    // 排除动态字段后生成请求缓存键。
    override fun cacheKeyFactory(url: Url): (Set<String>) -> String {
        val snapshot = bodyParam.toList()
        return queryCacheKey(url) { excluded ->
            val filtered = snapshot.map { value ->
                // 只过滤数组内的对象字段，保留其他元素。
                if (value is Map<*, *>) value.filterKeys { it !in excluded } else value
            }
            listOf(KeyValuePair("json", jsonString(filtered)))
        }
    }
}
