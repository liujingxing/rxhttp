package rxhttp.internal

import io.ktor.serialization.kotlinx.json.DefaultJson
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.*
import kotlinx.serialization.serializer
import kotlin.reflect.KType

/**
 * - Author: liujingxing
 * - Date: 2026-12-11 18:04:21 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */

// 异构字段不能用 Any 的序列化器，先组装为有明确类型的 JSON 树。
internal fun jsonFields(value: Any): JsonElement = value.asJson()

// 以 JSON 树的文本形式区分字段类型和嵌套层次。
internal fun jsonString(value: Any, type: KType? = null): String =
    // 直接设置的模型保留泛型类型，动态字段继续按 JSON 树生成缓存键。
    if (type != null) DefaultJson.encodeToString(serializer(type), value) else value.asJson().toString()

// 按值类型递归构造对应的 JSON 节点。
private fun Any?.asJson(): JsonElement = when (this) {
    null -> JsonNull
    // JsonObject 和 JsonArray 可能包装可变集合，交给下方 Map 和 Iterable 分支递归复制。
    is JsonPrimitive -> this
    is String -> JsonPrimitive(this)
    is Char -> JsonPrimitive(toString())
    is Boolean -> JsonPrimitive(this)
    is Number -> JsonPrimitive(this)
    is Map<*, *> -> JsonObject(entries.associate { (key, value) -> key.toString() to value.asJson() })
    is Iterable<*> -> JsonArray(map { it.asJson() })
    is Array<*> -> JsonArray(map { it.asJson() })
    else -> encodeWithSerializer(this)
}

// 通过运行时类型查找序列化器并编码对象。
@OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)
@Suppress("UNCHECKED_CAST")
private fun encodeWithSerializer(value: Any): JsonElement {
    val klass = value::class as kotlin.reflect.KClass<Any>
    val serializer: KSerializer<Any> = DefaultJson.serializersModule.getContextual(klass)
        ?: serializer(klass, emptyList(), false) as KSerializer<Any>
    return DefaultJson.encodeToJsonElement(serializer, value)
}
