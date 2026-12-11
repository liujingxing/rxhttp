package com.example.httpsender.interceptor

import com.example.httpsender.entity.User
import okhttp3.Interceptor
import okhttp3.Response
import rxhttp.wrapper.param.RxHttp
import java.io.IOException
import java.util.concurrent.atomic.AtomicReference

/**
 * - Author: liujingxing
 * - Date: 2026-12-14 17:10:26 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
class TokenInterceptor : Interceptor {
    private val token = AtomicReference<String>()

    // 凭证过期时刷新并重发一次请求。
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val response = chain.proceed(request)
        // 未标记过期时保留原响应。
        if (response.header("xxx") != "-1") return response
        response.close()
        token.set(null)
        // 刷新失败时沿用原请求，不覆盖请求头。
        val refreshed = refreshToken() ?: return chain.proceed(request)
        return chain.proceed(request.newBuilder().header("xxx", refreshed).build())
    }

    // 串行刷新凭证，失败时由调用方重发原请求。
    @Synchronized
    private fun refreshToken(): String? {
        // 复用其他请求已刷新的凭证。
        token.get()?.let { return it }
        return try {
            RxHttp.postForm("/refreshToken/...").executeString().also {
                token.set(it)
                User.get().token = it
            }
        } catch (_: IOException) {
            null
        }
    }
}
