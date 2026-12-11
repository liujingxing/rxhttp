package com.example.httpsender.requests

import android.content.Context
import androidx.core.net.toUri
import com.example.httpsender.entity.Article
import com.example.httpsender.entity.Location
import com.example.httpsender.entity.Name
import com.example.httpsender.entity.NewsDataXml
import com.example.httpsender.entity.PageList
import com.example.httpsender.entity.Url
import com.example.httpsender.kt.errorMsg
import com.example.httpsender.kt.show
import com.example.httpsender.parser.Android10DownloadFactory
import com.google.gson.Gson
import java.io.File
import kotlinx.coroutines.flow.catch
import rxhttp.toDownloadFlow
import rxhttp.toFlow
import rxhttp.wrapper.param.RxHttp
import rxhttp.wrapper.param.toFlowResponse

/**
 * - Author: liujingxing
 * - Date: 2026-12-14 17:10:26 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
internal class FlowRequests(private val context: Context) : Requests() {

    // 查询第 0 页文章。
    override suspend fun sendGet() {
        RxHttp.get("/article/list/0/json")
            .toFlowResponse<PageList<Article>>()
            .catch {
                result = it.errorMsg
                it.show()
            }.collect {
                result = Gson().toJson(it)
            }
    }

    // 按关键词提交表单。
    override suspend fun sendPostForm() {
        RxHttp.postForm("/article/query/0/json")
            .add("k", "性能优化")
            .toFlowResponse<PageList<Article>>()
            .catch {
                result = it.errorMsg
                it.show()
            }.collect {
                result = Gson().toJson(it)
            }
    }

    // 提交包含位置的 JSON 对象。
    override suspend fun sendPostJson() {
        /*
           发送以下User对象
           {"name":"张三","sex":1,"height":180,"weight":70,
           "interest":["羽毛球","游泳"],
           "location":{"latitude":30.7866,"longitude":120.6788},
           "address":{"street":"科技园路.","city":"江苏苏州","country":"中国"}}
         */
        val interestList: MutableList<String> = ArrayList() //爱好
        interestList.add("羽毛球")
        interestList.add("游泳")
        val address = """
            {"street":"科技园路.","city":"江苏苏州","country":"中国"}
        """.trimIndent()
        RxHttp.postJson("/article/list/0/json")
            .add("name", "张三")
            .add("sex", 1)
            .addAll("""{"height":180,"weight":70}""") //通过addAll系列方法添加多个参数
            .add("interest", interestList) //添加数组对象
            .add("location", Location(120.6788, 30.7866)) //添加位置对象
            .addJsonElement("address", address) //通过字符串添加一个对象
            .toFlow<String>()
            .catch {
                result = it.errorMsg
                it.show()
            }.collect {
                result = it
            }
    }

    // 提交由不同类型组成的 JSON 数组。
    override suspend fun sendPostJsonArray() {
        /*
           发送以下Json数组
           [{"name":"张三"},{"name":"李四"},{"name":"王五"},{"name":"赵六"},{"name":"杨七"}]
         */
        val names: MutableList<Name?> = ArrayList()
        names.add(Name("赵六"))
        names.add(Name("杨七"))
        RxHttp.postJsonArray("/article/list/0/json")
            .add("name", "张三")
            .add(Name("李四"))
            .addJsonElement("""{"name":"王五"}""")
            .addAll(names)
            .toFlow<String>()
            .catch {
                result = it.errorMsg
                it.show()
            }.collect {
                result = it
            }
    }

    // 提交 XML 请求并解析线路信息。
    override suspend fun xmlConverter() {
        RxHttp.postBody("http://webservices.nextbus.com/service/publicXMLFeed?command=routeConfig&a=sf-muni")
            .setBody(Name("张三"))
            .setXmlConverter()
            .toFlow<NewsDataXml>()
            .catch {
                result = it.errorMsg
                it.show()
            }.collect {
                result = Gson().toJson(it)
            }
    }

    // 上传本地文件并记录进度。
    override suspend fun upload() {
        RxHttp.postForm(Url.UPLOAD_URL)
            .addFile("file", File("xxxx/1.png"))
            .toFlow<String>()
            .onProgress {
                val currentProgress = it.progress //当前进度 0-100
                val currentSize = it.currentSize //当前已上传的字节大小
                val totalSize = it.totalSize //要上传的总字节大小
                append("\n$it")
            }.catch {
                append("\n${it.errorMsg}")
                it.show()
            }.collect {
                append("\n上传成功 : $it")
            }
    }

    // 通过内容 URI 上传文件。
    override suspend fun uploadAndroid10() {
        val uri = "content://media/external/downloads/13417".toUri()
        RxHttp.postForm(Url.UPLOAD_URL)
            .addPart(context, "file", uri)
            .toFlow<String>()
            .onProgress {
                val currentProgress = it.progress //当前进度 0-100
                val currentSize = it.currentSize //当前已上传的字节大小
                val totalSize = it.totalSize //要上传的总字节大小
                append("\n$it")
            }.catch {
                append("\n${it.errorMsg}")
                it.show()
            }.collect {
                append("\n上传成功 : $it")
            }
    }

    // 下载到缓存目录。
    override suspend fun download() {
        val destPath = "${context.externalCacheDir}/${System.currentTimeMillis()}.apk"
        RxHttp.get(Url.DOWNLOAD_URL)
            .toDownloadFlow(destPath)
            .onProgress {
                val currentProgress = it.progress //当前进度 0-100
                val currentSize = it.currentSize //当前已下载的字节大小
                val totalSize = it.totalSize //要下载的总字节大小
                append("\n$it")
            }.catch {
                append("\n${it.errorMsg}") //异常回调
                it.show()
            }.collect {
                append("\n下载完成, $it")
            }
    }

    // 从已有文件长度继续下载。
    override suspend fun appendDownload() {
        val destPath = "${context.externalCacheDir}/Miaobo.apk"
        RxHttp.get(Url.DOWNLOAD_URL)
            .toDownloadFlow(destPath, true)
            .onProgress {
                val currentProgress = it.progress //当前进度 0-100
                val currentSize = it.currentSize //当前已下载的字节大小
                val totalSize = it.totalSize //要下载的总字节大小
                append("\n$it")
            }.catch {
                append("\n${it.errorMsg}")
                it.show()
            }.collect {
                append("\n下载完成, $it")
            }
    }

    // 通过媒体库工厂选择下载目标。
    override suspend fun downloadAndroid10() {
        val factory = Android10DownloadFactory(context, "miaobo.apk")
        RxHttp.get(Url.DOWNLOAD_URL)
            .toDownloadFlow(factory)
            .onProgress {
                val currentProgress = it.progress //当前进度 0-100
                val currentSize = it.currentSize //当前已下载的字节大小
                val totalSize = it.totalSize //要下载的总字节大小
                append("\n$it")
            }.catch {
                append("\n${it.errorMsg}")
                it.show()
            }.collect {
                append("\n下载完成, $it")
            }
    }

    // 从已有媒体记录继续下载。
    override suspend fun appendDownloadAndroid10() {
        val factory = Android10DownloadFactory(context, "miaobo.apk")
        RxHttp.get(Url.DOWNLOAD_URL)
            .toDownloadFlow(factory, true)
            .onProgress {
                val currentProgress = it.progress //当前进度 0-100
                val currentSize = it.currentSize //当前已下载的字节大小
                val totalSize = it.totalSize //要下载的总字节大小
                append("\n$it")
            }.catch {
                append("\n${it.errorMsg}")
                it.show()
            }.collect {
                append("\n下载完成, $it")
            }
    }
}
