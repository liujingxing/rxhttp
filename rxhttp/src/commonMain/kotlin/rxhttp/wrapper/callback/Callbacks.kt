package rxhttp.wrapper.callback

import io.ktor.http.ContentType
import io.ktor.http.content.OutgoingContent
import kotlinx.io.IOException
import kotlin.jvm.JvmField
import kotlin.reflect.KType

fun interface Consumer<T> {
    fun accept(value: T)
}

fun interface Function<T, R> {
    fun apply(value: T): R
}

fun interface ProgressCallback {
    fun onProgress(currentSize: Long, totalSize: Long, speed: Long)
}

interface IConverter {
    @Throws(IOException::class)
    fun <T> convert(text: String, type: KType): T
    @Throws(IOException::class)
    fun convert(value: Any): OutgoingContent
}


interface JsonConverter : IConverter {
    companion object {
        @JvmField val MEDIA_TYPE: ContentType = ContentType.Application.Json
    }
}

interface BinaryResponseConverter : IConverter {
    @Throws(IOException::class)
    fun <T> convert(bytes: ByteArray, type: KType): T
}
