@file:OptIn(ExperimentalStdlibApi::class)

package rxhttp.wrapper.parse

import rxhttp.RxHttpPlugins
import rxhttp.wrapper.converter.BinaryConverter
import rxhttp.wrapper.converter.JvmConverter
import rxhttp.wrapper.entity.OkResponse
import io.ktor.client.call.save
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsBytes
import io.ktor.client.statement.bodyAsText
import rxhttp.wrapper.http.requestOptions
import rxhttp.wrapper.http.requireSuccessful
import java.lang.reflect.ParameterizedType
import java.lang.reflect.Type
import kotlin.reflect.KType
import kotlin.reflect.javaType

actual object SmartParser {
    actual fun <T> wrap(type: KType): Parser<T> =
        specialParser(type.javaType) ?: kTypeParser(type)

    private fun <T> specialParser(type: Type): Parser<T>? {
        val decoder = platformBinaryDecoder(type) ?: return null
        @Suppress("UNCHECKED_CAST")
        return Parser { response ->
            response.requireSuccessful()
            decoder(response.bodyAsBytes()) as T
        }
    }

    fun <T> wrap(type: Type): Parser<T> {
        if (type is ParameterizedType && type.rawType == OkResponse::class.java) {
            @Suppress("UNCHECKED_CAST")
            return OkResponseParser(wrap<Any?>(type.actualTypeArguments.single())) as Parser<T>
        }
        specialParser<T>(type)?.let { return it }
        @Suppress("UNCHECKED_CAST")
        return Parser { response ->
            response.requireSuccessful()
            when (type) {
                ByteArray::class.java -> response.bodyAsBytes() as T
                HttpResponse::class.java -> response.call.save().response as T
                else -> response.convertJvm(type)
            }
        }
    }
}

abstract class TypeParser<T> : Parser<T> {
    @JvmField
    protected val types: Array<out Type>

    protected constructor() {
        types = (javaClass.genericSuperclass as? ParameterizedType)?.actualTypeArguments
            ?: throw IllegalStateException("Missing type parameter")
    }

    protected constructor(vararg types: Type) {
        this.types = types.copyOf()
    }
}

internal suspend fun <T> HttpResponse.convertJvm(type: Type): T {
    val selected = requestOptions.converter ?: RxHttpPlugins.getConverter()
    if (type != String::class.java && selected is BinaryConverter) return selected.convert(bodyAsBytes(), type)
    val raw = bodyAsText()
    val text = if (requestOptions.decoderEnabled) RxHttpPlugins.onResultDecoder(raw) else raw
    @Suppress("UNCHECKED_CAST")
    if (type == String::class.java) return text as T
    return (selected as? JvmConverter ?: throw IllegalStateException("The configured converter does not support java.lang.reflect.Type"))
        .convert(text, type)
}

internal expect fun platformBinaryDecoder(type: Type): ((ByteArray) -> Any?)?
