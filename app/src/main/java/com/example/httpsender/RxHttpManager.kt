package com.example.httpsender

import android.app.Application
import okhttp3.OkHttpClient
import rxhttp.RxHttpPlugins
import rxhttp.wrapper.annotation.Converter
import rxhttp.wrapper.annotation.OkClient
import rxhttp.wrapper.callback.IConverter
import rxhttp.wrapper.converter.FastJsonConverter
import rxhttp.wrapper.converter.XmlConverter
import rxhttp.wrapper.cookie.CookieStore
import rxhttp.wrapper.ssl.HttpsUtils
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * - Author: liujingxing
 * - Date: 2026-12-14 17:10:26 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
open class RxHttpManager {
    companion object {
        @JvmField
        @Converter(name = "XmlConverter")
        var xmlConverter: IConverter = XmlConverter.create()

        @JvmField
        @Converter(name = "FastJsonConverter")
        var fastJsonConverter: IConverter = FastJsonConverter.create()

        @JvmField
        @OkClient(name = "SimpleClient", className = "Simple")
        var simpleClient = OkHttpClient.Builder().build()

        // 为示例配置客户端、Cookie 和公共请求参数。
        @JvmStatic
        fun init(context: Application) {
            val file = File(context.externalCacheDir, "RxHttpCookie")
            val sslParams = HttpsUtils.getSslSocketFactory()
            val client = OkHttpClient.Builder()
                .cookieJar(CookieStore(file))
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(10, TimeUnit.SECONDS)
                .writeTimeout(10, TimeUnit.SECONDS)
                .sslSocketFactory(sslParams.sSLSocketFactory, sslParams.trustManager)
                .hostnameVerifier { _, _ -> true }
                .build()
            RxHttpPlugins.init(client)
                .setDebug(BuildConfig.DEBUG, false, 2)
                .setOnParamAssembly { p ->
                    val method = p.method
                    // GET 请求将方法标识追加到查询串。
                    if (method.isGet()) {
                        p.add("method", "get")
                    } else if (method.isPost()) {
                        // POST 交由请求体处理，其他方法只附加下方的公共字段。
                        p.add("method", "post")
                    }
                    p.add("versionName", "1.0.0")
                        .add("time", System.currentTimeMillis())
                        .addHeader("deviceType", "android")
                }
        }
    }
}
