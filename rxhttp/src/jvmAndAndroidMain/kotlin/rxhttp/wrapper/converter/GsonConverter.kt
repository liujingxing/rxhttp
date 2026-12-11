package rxhttp.wrapper.converter

import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import okhttp3.MediaType
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.ResponseBody
import okio.Buffer
import rxhttp.RxHttpPlugins
import rxhttp.wrapper.callback.JsonConverter
import rxhttp.wrapper.utils.GsonUtil
import java.io.IOException
import java.io.OutputStreamWriter
import java.lang.reflect.Type

class GsonConverter private constructor(
    private val gson: Gson,
    private val contentType: MediaType?,
) : JsonConverter {
    @Throws(IOException::class)
    @Suppress("UNCHECKED_CAST")
    override fun <T> convert(body: ResponseBody, type: Type, needDecodeResult: Boolean): T & Any {
        try {
            val parsed: T? = if (needDecodeResult || type === String::class.java) {
                var result = body.string()
                if (needDecodeResult) result = RxHttpPlugins.onResultDecoder(result)
                if (type === String::class.java) return result as (T & Any)
                gson.fromJson(result, type)
            } else {
                gson.fromJson(body.charStream(), type)
            }
            return parsed ?: throw IllegalStateException("GsonConverter Could not deserialize body as $type")
        } finally {
            body.close()
        }
    }

    @Throws(IOException::class)
    @Suppress("UNCHECKED_CAST")
    override fun <T> convert(value: T): RequestBody {
        val typeToken = TypeToken.get(value!!.javaClass) as TypeToken<T>
        val adapter = gson.getAdapter(typeToken)
        val buffer = Buffer()
        val writer = OutputStreamWriter(buffer.outputStream(), Charsets.UTF_8)
        val jsonWriter = gson.newJsonWriter(writer)
        adapter.write(jsonWriter, value)
        jsonWriter.close()
        return buffer.readByteString().toRequestBody(contentType)
    }

    companion object {
        @JvmStatic
        fun create(): GsonConverter = create(GsonUtil.buildGson())

        @JvmStatic
        fun create(gson: Gson?): GsonConverter = create(gson, JsonConverter.MEDIA_TYPE)

        @JvmStatic
        fun create(gson: Gson?, contentType: MediaType?): GsonConverter {
            if (gson == null) throw NullPointerException("gson == null")
            return GsonConverter(gson, contentType)
        }
    }
}
