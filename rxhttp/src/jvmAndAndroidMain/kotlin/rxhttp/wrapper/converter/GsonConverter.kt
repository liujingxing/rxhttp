@file:OptIn(ExperimentalStdlibApi::class)

package rxhttp.wrapper.converter

import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.JsonParser
import io.ktor.http.ContentType
import io.ktor.http.content.OutgoingContent
import io.ktor.http.content.TextContent
import kotlinx.serialization.json.JsonElement
import rxhttp.wrapper.callback.BinaryResponseConverter
import rxhttp.wrapper.callback.IConverter
import rxhttp.wrapper.callback.JsonConverter
import java.io.IOException
import java.lang.reflect.Type
import kotlin.reflect.KType
import kotlin.reflect.javaType

interface JvmConverter : IConverter {
    @Throws(IOException::class)
    fun <T> convert(text: String, type: Type): T
    override fun <T> convert(text: String, type: KType): T = convert(text, type.javaType)
}

interface BinaryConverter : JvmConverter, BinaryResponseConverter {
    @Throws(IOException::class)
    fun <T> convert(bytes: ByteArray, type: Type): T
    override fun <T> convert(bytes: ByteArray, type: KType): T = convert(bytes, type.javaType)
    override fun <T> convert(text: String, type: Type): T = convert(text.encodeToByteArray(), type)
}

class GsonConverter private constructor(
    private val gson: Gson,
    private val contentType: ContentType,
) : JvmConverter, JsonConverter {
    override fun <T> convert(text: String, type: Type): T = gson.fromJson(text, type)

    override fun convert(value: Any): OutgoingContent = TextContent(gson.toJson(value.forGson()), contentType)

    private fun Any?.forGson(): Any? = when (this) {
        is JsonElement -> JsonParser.parseString(toString())
        is Map<*, *> -> mapValues { (_, value) -> value.forGson() }
        is Iterable<*> -> map { it.forGson() }
        is Array<*> -> map { it.forGson() }
        else -> this
    }

    companion object {
        @JvmStatic
        @JvmOverloads
        fun create(gson: Gson = GsonBuilder().serializeNulls().disableHtmlEscaping().create(),
                   contentType: ContentType = ContentType.Application.Json): GsonConverter = GsonConverter(gson, contentType)
    }
}
