@file:JvmName("KotlinSerializationConverter")

package rxhttp.wrapper.converter

import kotlinx.serialization.StringFormat
import kotlinx.serialization.serializer
import okhttp3.MediaType
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.ResponseBody
import rxhttp.RxHttpPlugins
import rxhttp.wrapper.callback.JsonConverter
import rxhttp.wrapper.utils.JSONStringer
import java.lang.reflect.Type

class SerializationConverter(
    private val format: StringFormat,
    private val contentType: MediaType?,
) : JsonConverter {

    // 按目标类型解析响应正文。
    @Suppress("UNCHECKED_CAST")
    override fun <T> convert(
        body: ResponseBody,
        type: Type,
        needDecodeResult: Boolean
    ): T & Any {
        var json = body.string()
        // 按请求约定先解码响应。
        if (needDecodeResult) {
            json = RxHttpPlugins.onResultDecoder(json)
        }
        // 字符串目标跳过对象反序列化。
        if (type == String::class.java) {
            return json as (T & Any)
        }
        val serializer = format.serializersModule.serializer(type)
        return format.decodeFromString(serializer, json) as (T & Any)
    }

    // 将业务值序列化为请求体。
    override fun <T> convert(value: T): RequestBody {
        // 区分集合、映射与普通对象的序列化方式。
        val json = when (value) {
            is Collection<*> -> {
                JSONStringer().setSerializeCallback {
                    val serializer = format.serializersModule.serializer(it.javaClass)
                    format.encodeToString(serializer, it)
                }.write(value).toString()
            }
            is Map<*, *> -> {
                JSONStringer().setSerializeCallback {
                    val serializer = format.serializersModule.serializer(it.javaClass)
                    format.encodeToString(serializer, it)
                }.write(value).toString()
            }
            else -> {
                val serializer = format.serializersModule.serializer(value!!::class.java)
                format.encodeToString(serializer, value)
            }
        }
        return json.toRequestBody(contentType)
    }
}

// 将序列化格式适配为HTTP转换器。
@JvmOverloads
@JvmName("create")
fun StringFormat.asConverter(contentType: MediaType? = JsonConverter.MEDIA_TYPE) =
    SerializationConverter(this, contentType)