package rxhttp.wrapper.param

import okhttp3.RequestBody

open class NoBodyParam(url: String, method: Method) : AbstractParam<NoBodyParam>(url, method) {
    override fun add(key: String?, value: Any?): NoBodyParam = addQuery(key, value)

    open fun addEncoded(key: String?, value: Any?): NoBodyParam = addEncodedQuery(key, value)

    open fun addAllEncoded(map: Map<String, *>): NoBodyParam = addAllEncodedQuery(map)

    final override fun getRequestBody(): RequestBody? = null

    override fun toString(): String {
        val url = getSimpleUrl()
        return if (url.startsWith("http")) getUrl() else url
    }
}
