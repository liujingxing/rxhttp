package com.example.httpsender

import android.app.Application
import android.util.Log
import com.example.httpsender.entity.Url
import io.ktor.client.HttpClient
import io.ktor.client.plugins.cookies.HttpCookies
import rxhttp.RxHttpPlugins
import rxhttp.wrapper.annotation.Converter
import rxhttp.wrapper.annotation.KtorClient
import rxhttp.wrapper.callback.IConverter
import rxhttp.wrapper.converter.FastJsonConverter
import rxhttp.wrapper.converter.XmlConverter
import rxhttp.wrapper.cookie.CookieStore
import rxhttp.wrapper.cookie.LegacyCookieImporter
import java.io.File
import java.io.IOException

object RxHttpManager {
    @JvmField
    @Converter(name = "XmlConverter")
    val xmlConverter: IConverter = XmlConverter.create()

    @JvmField
    @Converter(name = "FastJsonConverter")
    val fastJsonConverter: IConverter = FastJsonConverter.create()

    @JvmField
    @KtorClient(name = "SimpleClient", className = "Simple")
    val simpleClient: HttpClient = RxHttpPlugins.getHttpClient()

    @JvmStatic
    fun init(context: Application) {
        val cookieDirectory = File(context.cacheDir, "RxHttpCookie")
        val cookieStore = CookieStore(cookieDirectory.absolutePath)
        val legacyDirectory = context.externalCacheDir?.let { File(it, "RxHttpCookie") }
        val client = simpleClient.config {
            install(HttpCookies) {
                storage = cookieStore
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
            .setDebug(BuildConfig.DEBUG, false, 2)
            .setOnParamAssembly { param ->
                when {
                    param.method.isGet() -> param.add("method", "get")
                    param.method.isPost() -> param.add("method", "post")
                }
                param.add("versionName", "1.0.0")
                    .add("time", System.currentTimeMillis())
                    .addHeader("deviceType", "android")
            }
    }
}
