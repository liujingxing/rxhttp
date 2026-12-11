package rxhttp.wrapper.utils

import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.JsonDeserializer
import com.google.gson.JsonElement
import com.google.gson.JsonPrimitive
import com.google.gson.JsonSyntaxException
import java.lang.reflect.Type

open class GsonUtil {
    companion object {
        private val string = JsonDeserializer<String> { json, _, _ ->
            if (json is JsonPrimitive) json.asString else json.toString()
        }
        private val integer = JsonDeserializer<Int> { json, _, _ -> if (isEmpty(json)) 0 else json.asInt }
        private val float = JsonDeserializer<Float> { json, _, _ -> if (isEmpty(json)) 0f else json.asFloat }
        private val double = JsonDeserializer<Double> { json, _, _ -> if (isEmpty(json)) 0.0 else json.asDouble }
        private val long = JsonDeserializer<Long> { json, _, _ -> if (isEmpty(json)) 0L else json.asLong }

        @JvmStatic
        fun <T> getObject(json: String?, type: Type?): T? = try {
            fromJson<T>(json, type)
        } catch (ignore: Exception) {
            null
        }

        @JvmStatic
        fun <T> fromJson(json: String?, type: Type?): T & Any =
            buildGson().fromJson<T>(json, type)
                ?: throw JsonSyntaxException("The string '$json' could not be deserialized to $type object")

        @JvmStatic
        fun toJson(value: Any?): String = buildGson().toJson(value)

        @JvmStatic
        fun buildGson(): Gson = GsonHolder.gson

        private fun isEmpty(element: JsonElement): Boolean = try {
            val str = element.asString
            str == "" || str == "null"
        } catch (ignore: Exception) {
            false
        }

        private object GsonHolder {
            val gson: Gson = GsonBuilder()
                .disableHtmlEscaping()
                .registerTypeAdapter(String::class.java, string)
                .registerTypeAdapter(Int::class.java, integer)
                .registerTypeAdapter(Int::class.javaObjectType, integer)
                .registerTypeAdapter(Float::class.java, float)
                .registerTypeAdapter(Float::class.javaObjectType, float)
                .registerTypeAdapter(Double::class.java, double)
                .registerTypeAdapter(Double::class.javaObjectType, double)
                .registerTypeAdapter(Long::class.java, long)
                .registerTypeAdapter(Long::class.javaObjectType, long)
                .create()
        }
    }
}
