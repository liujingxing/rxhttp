package com.example.httpsender.param

import com.google.gson.GsonBuilder
import io.ktor.http.HttpMethod
import io.ktor.http.ContentType
import io.ktor.http.content.ByteArrayContent
import io.ktor.http.content.OutgoingContent
import rxhttp.wrapper.annotation.Param
import rxhttp.wrapper.param.JsonParam

/**
 * User: ljx
 * Date: 2019/1/25
 * Time: 19:32
 */
@Param(methodName = "postEncryptJson")
class PostEncryptJsonParam(url: String) : JsonParam(url, HttpMethod.Post) {

    private val gson = GsonBuilder().serializeNulls().disableHtmlEscaping().create()
    private val jsonContentType = ContentType.parse("application/json; charset=utf-8")
    /**
     * @return 根据自己的业务需求返回对应的RequestBody
     */
    override fun getRequestBody(): OutgoingContent {
        //我们要发送Post请求，参数以加密后的json形式发出
        //第一步，将参数转换为Json字符串
        val json = if (bodyParam.isEmpty()) "" else gson.toJson(bodyParam)
        //第二步，加密
        val encryptByte = encrypt(json, "RxHttp")
        //第三部，创建RequestBody并返回
        return ByteArrayContent(checkNotNull(encryptByte) { "Provide the encryption implementation" }, jsonContentType)
    }

    /**
     * @param content  要加密的字符串
     * @param password 密码
     * @return 加密后的字节数组
     */
    private fun encrypt(content: String, password: String): ByteArray? {
        //加码代码省略
        return null
    }
}
