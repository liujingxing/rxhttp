package rxhttp.wrapper.converter

import io.ktor.http.ContentType
import io.ktor.http.content.OutgoingContent
import io.ktor.http.content.TextContent
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.serializer
import rxhttp.wrapper.callback.JsonConverter
import kotlin.reflect.KType

class KotlinxJsonConverter(private val json: Json = Json { ignoreUnknownKeys = true }) : JsonConverter {
    @Suppress("UNCHECKED_CAST")
    override fun <T> convert(text: String, type: KType): T =
        json.decodeFromString(json.serializersModule.serializer(type), text) as T

    override fun convert(value: Any): OutgoingContent = TextContent(
        json.encodeToString(JsonElement.serializer(), value.asJson()),
        ContentType.Application.Json,
    )

    private fun Any?.asJson(): JsonElement = when (this) {
        null -> JsonNull
        is JsonElement -> this
        is String -> JsonPrimitive(this)
        is Char -> JsonPrimitive(toString())
        is Boolean -> JsonPrimitive(this)
        is Number -> JsonPrimitive(this)
        is Map<*, *> -> JsonObject(entries.associate { (key, value) -> key.toString() to value.asJson() })
        is Iterable<*> -> JsonArray(map { it.asJson() })
        is Array<*> -> JsonArray(map { it.asJson() })
        else -> encodeWithSerializer(this)
    }

    @OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)
    @Suppress("UNCHECKED_CAST")
    private fun encodeWithSerializer(value: Any): JsonElement {
        val klass = value::class as kotlin.reflect.KClass<Any>
        val serializer: KSerializer<Any> = json.serializersModule.getContextual(klass)
            ?: serializer(klass, emptyList(), false) as KSerializer<Any>
        return json.encodeToJsonElement(serializer, value)
    }
}
