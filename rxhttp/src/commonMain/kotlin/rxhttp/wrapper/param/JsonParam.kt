package rxhttp.wrapper.param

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

open class JsonParam(url: String, method: Method) : AbstractBodyParam<JsonParam>(url, method) {
    private var values: MutableMap<String?, Any?>? = null
    open val bodyParam: MutableMap<String?, Any?>? get() = values

    override fun getRequestBody(): RequestBody {
        val body = values ?: return ByteArray(0).toRequestBody()
        return convert(body)
    }

    private fun initBody() {
        if (values == null) values = LinkedHashMap()
    }

    override fun add(key: String?, value: Any?) = apply {
        initBody()
        values!![key] = value
    }

    open fun addAll(jsonObject: String): JsonParam = addAll(JsonParser.parseString(jsonObject).asJsonObject)

    open fun addAll(jsonObject: JsonObject): JsonParam = addAll(jsonObject.toMap())

    override fun addAll(map: Map<String, *>): JsonParam {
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
        return "JsonParam{url = $url bodyParam = $values}"
    }
}
