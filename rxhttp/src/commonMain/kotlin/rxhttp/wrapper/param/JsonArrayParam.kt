package rxhttp.wrapper.param

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import rxhttp.RxHttpPlugins
import rxhttp.wrapper.callback.IConverter
import rxhttp.wrapper.callback.JsonConverter
import rxhttp.wrapper.utils.BuildUtil
import rxhttp.wrapper.utils.CacheUtil
import rxhttp.wrapper.utils.GsonUtil
import rxhttp.wrapper.utils.toAny
import rxhttp.wrapper.utils.toMap
import rxhttp.wrapper.utils.toList

open class JsonArrayParam(url: String, method: Method) : AbstractBodyParam<JsonArrayParam>(url, method) {
    private var values: MutableList<Any?>? = null
    open val bodyParam: MutableList<Any?>? get() = values

    override fun getRequestBody(): RequestBody {
        val body = values ?: return ByteArray(0).toRequestBody()
        return convert(body)
    }

    private fun initBody() {
        if (values == null) values = ArrayList()
    }

    open fun add(value: Any?) = apply {
        initBody()
        values!!.add(value)
    }

    override fun add(key: String?, value: Any?): JsonArrayParam {
        val map = HashMap<String?, Any?>()
        map[key] = value
        return add(map)
    }

    open fun addAll(jsonElement: String): JsonArrayParam {
        val element = JsonParser.parseString(jsonElement)
        if (element.isJsonArray) return addAll(element.asJsonArray)
        if (element.isJsonObject) return addAll(element.asJsonObject)
        return add(element.toAny())
    }

    open fun addAll(array: JsonArray): JsonArrayParam = addAll(array.toList())

    open fun addAll(list: List<*>) = apply {
        initBody()
        for (value in list) add(value)
    }

    open fun addJsonElement(json: String) = add(JsonParser.parseString(json).toAny())

    open fun addAll(jsonObject: JsonObject): JsonArrayParam = addAll(jsonObject.toMap())

    override fun addAll(map: Map<String, *>): JsonArrayParam {
        initBody()
        return super.addAll(map)
    }

    open fun addJsonElement(key: String, json: String) = add(key, JsonParser.parseString(json).toAny())

    override fun buildCacheKey(): String {
        val queryPairs = CacheUtil.excludeCacheKey(getQueryParam())
        val url = BuildUtil.getHttpUrl(getSimpleUrl(), queryPairs, getPaths())
        val json = GsonUtil.toJson(CacheUtil.excludeCacheKey(values))
        return url.newBuilder().addQueryParameter("json", json).toString()
    }

    override fun getConverter(): IConverter {
        val converter = super.getConverter()
        return if (converter is JsonConverter) converter else RxHttpPlugins.getConverter()
    }

    override fun toString(): String {
        val url = if (getSimpleUrl().startsWith("http")) getUrl() else getSimpleUrl()
        return "JsonArrayParam{url = $url bodyParam = $values}"
    }
}
