package rxhttp.wrapper.param

import okhttp3.MediaType
import okhttp3.MultipartBody
import okhttp3.MultipartBody.Part
import okhttp3.RequestBody
import rxhttp.wrapper.entity.KeyValuePair
import rxhttp.wrapper.utils.BuildUtil
import rxhttp.wrapper.utils.CacheUtil

open class FormParam(url: String, method: Method) : AbstractBodyParam<FormParam>(url, method), IPart<FormParam> {
    private var multiType: MediaType? = null
    private var partList: MutableList<Part>? = null
    private var bodyParam: MutableList<KeyValuePair>? = null

    override fun add(key: String?, value: Any?): FormParam =
        if (value == null) this else add(KeyValuePair(key, value))

    open fun addEncoded(key: String?, value: Any?): FormParam =
        if (value == null) this else add(KeyValuePair(key, value, true))

    open fun addAllEncoded(map: Map<String, *>): FormParam {
        for ((key, value) in map) addEncoded(key, value)
        return this
    }

    open fun removeAllBody(key: String?) = apply { remove(bodyParam, key) }
    open fun removeAllBody() = apply { bodyParam?.clear() }

    open operator fun set(key: String?, value: Any?): FormParam {
        removeAllBody(key)
        return add(key, value)
    }

    open fun setEncoded(key: String?, value: Any?): FormParam {
        removeAllBody(key)
        return addEncoded(key, value)
    }

    private fun add(pair: KeyValuePair): FormParam {
        if (bodyParam == null) bodyParam = ArrayList()
        bodyParam!!.add(pair)
        return this
    }

    override fun addPart(part: Part): FormParam {
        if (partList == null) {
            partList = ArrayList()
            if (!isMultipart()) setMultiType(MultipartBody.FORM)
        }
        partList!!.add(part)
        return this
    }

    open fun setMultiType(multiType: MediaType?) = apply { this.multiType = multiType }
    open fun isMultipart() = multiType != null
    open fun getMultiType() = multiType

    override fun getRequestBody(): RequestBody =
        if (isMultipart()) BuildUtil.buildMultipartBody(multiType, bodyParam, partList)
        else BuildUtil.buildFormBody(bodyParam)

    open fun getPartList() = partList
    open fun getBodyParam() = bodyParam

    override fun buildCacheKey(): String {
        val pairs = ArrayList<KeyValuePair>()
        getQueryParam()?.let { pairs.addAll(it) }
        bodyParam?.let { pairs.addAll(it) }
        return BuildUtil.getHttpUrl(getSimpleUrl(), CacheUtil.excludeCacheKey(pairs), getPaths()).toString()
    }

    override fun toString(): String {
        val url = if (getSimpleUrl().startsWith("http")) getUrl() else getSimpleUrl()
        return "FormParam{url = $url bodyParam = $bodyParam}"
    }
}
