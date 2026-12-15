package rxhttp.wrapper.param

import io.ktor.http.HttpMethod
import io.ktor.http.Url
import io.ktor.http.content.ByteArrayContent
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import rxhttp.internal.jsonFields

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
    // 选择客户端后再过滤 JSON 字段，保留构建时的正文快照。
    override fun cacheKeyFactory(url: Url): (Set<String>) -> String =
        JsonCacheKey(queryCacheKey(url), bodyParam)
}

// 直接读取 Param.cacheKey 时按当前字段计算，构建请求后只保留当次快照。
internal class JsonCacheKey(
    private val urlKey: (Set<String>) -> String,
    private val fields: Any,
) : (Set<String>) -> String {
    // 尚未构建请求时也使用相同的编码和过滤规则。
    override fun invoke(excluded: Set<String>): String = bind(jsonFields(fields))(excluded)

    // 普通请求复用正文树，空正文或自定义编码的请求从字段生成独立快照。
    fun bind(body: Any): (Set<String>) -> String {
        val snapshot = body as? JsonElement ?: jsonFields(fields)
        val key = urlKey
        return { excluded ->
            // 排除对象顶层字段或数组各对象元素的顶层字段，保留嵌套数据。
            val filtered = when {
                excluded.isEmpty() -> snapshot
                snapshot is JsonObject -> snapshot.excluding(excluded)
                snapshot is JsonArray -> JsonArray(snapshot.map { (it as? JsonObject)?.excluding(excluded) ?: it })
                else -> snapshot
            }
            "json ${key(excluded)}\n$filtered"
        }
    }
}

// 过滤时创建新对象，不修改发送给 Ktor 的正文。
private fun JsonObject.excluding(keys: Set<String>) = JsonObject(filterKeys { it !in keys })

// 为无内容的请求提供空正文。
@kotlin.jvm.JvmSynthetic
internal fun emptyBody(): ByteArrayContent = ByteArrayContent(ByteArray(0))
