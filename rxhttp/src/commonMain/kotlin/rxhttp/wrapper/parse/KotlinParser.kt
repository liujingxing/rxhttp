package rxhttp.wrapper.parse

import io.ktor.client.call.save
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsBytes
import io.ktor.client.statement.bodyAsText
import rxhttp.RxHttpPlugins
import rxhttp.wrapper.callback.BinaryResponseConverter
import rxhttp.wrapper.entity.OkResponse
import rxhttp.wrapper.http.requestOptions
import rxhttp.wrapper.http.requireSuccessful
import kotlin.reflect.KType

internal fun <T> kTypeParser(type: KType): Parser<T> {
    if (type.classifier == OkResponse::class) {
        val bodyType = requireNotNull(type.arguments.single().type) { "OkResponse requires a concrete body type" }
        @Suppress("UNCHECKED_CAST")
        return OkResponseParser(SmartParser.wrap<Any?>(bodyType)) as Parser<T>
    }
    @Suppress("UNCHECKED_CAST")
    return Parser { response ->
        response.requireSuccessful()
        when (type.classifier) {
            ByteArray::class -> response.bodyAsBytes() as T
            HttpResponse::class -> response.call.save().response as T
            Unit::class -> Unit as T
            else -> {
                val converter = response.requestOptions.converter ?: RxHttpPlugins.getConverter()
                if (type.classifier != String::class && converter is BinaryResponseConverter) {
                    return@Parser converter.convert(response.bodyAsBytes(), type)
                }
                val raw = response.bodyAsText()
                val text = if (response.requestOptions.decoderEnabled) RxHttpPlugins.onResultDecoder(raw) else raw
                if (type.classifier == String::class) text as T else converter.convert(text, type)
            }
        }
    }
}
