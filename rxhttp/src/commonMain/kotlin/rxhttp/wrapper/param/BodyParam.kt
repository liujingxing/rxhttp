package rxhttp.wrapper.param

import okhttp3.RequestBody

/**
 * User: ljx
 * Date: 2019-09-11
 * Time: 11:52
 *
 * @param url    request url
 * @param method [Method.POST]、[Method.PUT]、[Method.DELETE]、[Method.PATCH]
 */
class BodyParam(
    url: String,
    method: Method,
) : AbstractBodyParam<BodyParam>(url, method) {

    //Content-Type: application/json; charset=utf-8
    private var body: Any? = null
    //The Content-Type depends on the RequestBody
    private var requestBody: RequestBody? = null

    // 指定请求正文。
    fun setBody(value: Any): BodyParam {
        body = value
        requestBody = null
        return this
    }

    // 指定请求正文。
    fun setBody(requestBody: RequestBody): BodyParam {
        this.requestBody = requestBody
        body = null
        return this
    }

    // 获取待发送的请求体。
    override fun getRequestBody(): RequestBody {
        // 对象需要通过转换器序列化，原始 RequestBody 可直接使用。
        if (body != null) requestBody = convert(body)
        return requestBody ?: throw NullPointerException("requestBody cannot be null, please call the setBody series methods")
    }

    // 原始请求体不接收键值字段，保持链式调用。
    override fun add(key: String?, value: Any?): BodyParam {
        key!!
        value!!
        return this
    }
}