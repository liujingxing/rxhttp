package com.example.httpsender

import android.app.Application
import android.util.Log
import com.example.httpsender.entity.Url
import io.ktor.client.HttpClient
import io.ktor.client.plugins.cookies.HttpCookies
import io.ktor.http.HttpMethod
import java.io.File
import java.io.IOException
import rxhttp.RxHttpPlugins
import rxhttp.wrapper.annotation.KtorClient
import rxhttp.wrapper.cookie.CookieStore
import rxhttp.wrapper.cookie.LegacyCookieImporter
import rxhttp.wrapper.http.RxHttpLogging

/**
 * - Author: liujingxing
 * - Date: 2026-12-14 17:10:26 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
object RxHttpManager {
    @JvmField
    @KtorClient(name = "SimpleClient", className = "Simple")
    val simpleClient: HttpClient = RxHttpPlugins.getHttpClient()

    // 初始化全局客户端及其请求配置。
    @JvmStatic
    fun init(context: Application) {
        val cookieDirectory = File(context.cacheDir, "RxHttpCookie")
        val cookieStore = CookieStore(cookieDirectory.absolutePath)
        val legacyDirectory = context.externalCacheDir?.let { File(it, "RxHttpCookie") }
        val client = simpleClient.config {
            // 正式包不安装正文日志插件。
            if (BuildConfig.DEBUG) install(RxHttpLogging) { indentSpaces = 2 }
            install(HttpCookies) {
                storage = cookieStore
                // 只在能访问外部缓存时迁移旧 Cookie。
                if (legacyDirectory != null) {
                    default {
                        try {
                            LegacyCookieImporter.importCookies(legacyDirectory, listOf(Url.baseUrl), cookieStore)
                        } catch (failure: IOException) {
                            Log.w("RxHttp", "Could not import the previous cookie store", failure)
                        }
                    }
                }
            }
        }
        RxHttpPlugins.init(client)
            .setOnParamAssembly { param ->
                // 按 HTTP 方法补充公共参数，其他方法保留原值。
                when (param.method) {
                    HttpMethod.Get -> param.add("method", "get")
                    HttpMethod.Post -> param.add("method", "post")
                }
                param.add("versionName", "1.0.0")
                    .add("time", System.currentTimeMillis())
                    .addHeader("deviceType", "android")
            }
    }
}
