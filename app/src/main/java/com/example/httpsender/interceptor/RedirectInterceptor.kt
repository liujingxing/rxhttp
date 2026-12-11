package com.example.httpsender.interceptor

import okhttp3.Interceptor
import okhttp3.Response

/**
 * - Author: liujingxing
 * - Date: 2026-12-14 17:10:26 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
class RedirectInterceptor : Interceptor {
    // 处理一次永久重定向。
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val response = chain.proceed(request)
        // 只跟随 308 响应。
        if (response.code != 308) return response
        // 未提供新地址时原样返回响应。
        val location = response.header("Location") ?: return response
        response.close()
        return chain.proceed(request.newBuilder().url(location).build())
    }
}
