package com.example.httpsender.param

import android.graphics.Point
import io.ktor.http.HttpMethod
import io.ktor.http.Url
import java.io.IOException
import rxhttp.wrapper.annotation.Param
import rxhttp.wrapper.param.NoBodyParam

/**
 * - Author: liujingxing
 * - Date: 2026-12-14 17:10:26 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
@Param(methodName = "getEncrypt")
class GetEncryptParam(url: String) : NoBodyParam(url, HttpMethod.Get) {
    // 演示泛型约束和可变参数转发。
    @Throws(IOException::class, IllegalArgumentException::class)
    fun <T : Point, R : CharSequence> test(a: List<R>, map: Map<T, R>, vararg b: Array<T>) = this

    // 在这里将查询参数转换为服务端约定的加密字符串。
    override fun getHttpUrl(): Url {
        val encrypted = StringBuilder()
        queryParam.forEach { pair ->
            val key = pair.key
            val value = pair.value
            // 按业务需要加密 key 和 value 后追加到 encrypted。
        }
        // 没有密文时保留原始查询串。
        return if (encrypted.isEmpty()) super.getHttpUrl() else Url("$simpleUrl?$encrypted")
    }
}
