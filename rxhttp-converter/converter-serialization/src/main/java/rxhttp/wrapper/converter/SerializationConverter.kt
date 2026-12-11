@file:JvmName("KotlinSerializationConverter")

package rxhttp.wrapper.converter

import io.ktor.http.ContentType
import io.ktor.http.content.OutgoingContent
import kotlinx.serialization.StringFormat
import kotlinx.serialization.json.Json
import kotlinx.serialization.serializer
import rxhttp.wrapper.callback.JsonConverter
import rxhttp.wrapper.utils.BuildUtil
import java.lang.reflect.Type

class SerializationConverter(
    private val format: StringFormat,
    private val contentType: ContentType?,
) : JvmConverter, JsonConverter {
    @Suppress("UNCHECKED_CAST")
    override fun <T> convert(text: String, type: Type): T =
        format.decodeFromString(format.serializersModule.serializer(type), text) as T

    override fun convert(value: Any): OutgoingContent {
        if (format is Json) {
            val body = KotlinxJsonConverter(format).convert(value) as OutgoingContent.ByteArrayContent
            val bytes = body.bytes()
            return BuildUtil.create(contentType, bytes, 0, bytes.size)
        }
        val serializer = format.serializersModule.serializer(value.javaClass)
        return BuildUtil.create(contentType, format.encodeToString(serializer, value))
    }
}

@JvmOverloads
@JvmName("create")
fun StringFormat.asConverter(contentType: ContentType? = JsonConverter.MEDIA_TYPE) =
    SerializationConverter(this, contentType)
