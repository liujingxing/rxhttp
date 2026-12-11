package rxhttp.wrapper.callback

import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.ResponseBody
import java.io.IOException
import java.lang.reflect.Type

interface IConverter {
    @Throws(IOException::class)
    fun <T> convert(body: ResponseBody, type: Type, needDecodeResult: Boolean): T & Any

    @Throws(IOException::class)
    fun <T> convert(value: T): RequestBody = ByteArray(0).toRequestBody()
}
