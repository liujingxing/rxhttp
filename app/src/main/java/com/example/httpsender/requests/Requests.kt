package com.example.httpsender.requests

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.httpsender.kt.errorMsg
import kotlinx.coroutines.CancellationException

/**
 * - Author: liujingxing
 * - Date: 2026-12-14 17:10:26 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
internal abstract class Requests {
    var result by mutableStateOf("")
        protected set

    // 追加最新传输事件。
    protected fun append(message: String) {
        result += message
    }

    // 只清空当前页日志，不取消请求。
    fun clear() {
        result = ""
    }

    // 分发操作，继续抛出取消异常，其他异常转换为提示。
    suspend fun execute(action: RequestAction) {
        try {
            action.run(this)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            result = failure.errorMsg
        }
    }

    // 查询第 0 页文章。
    abstract suspend fun sendGet()
    // 按关键词提交表单。
    abstract suspend fun sendPostForm()
    // 提交包含位置的 JSON 对象。
    abstract suspend fun sendPostJson()
    // 提交由不同类型组成的 JSON 数组。
    abstract suspend fun sendPostJsonArray()
    // 提交 XML 请求并解析线路信息。
    abstract suspend fun xmlConverter()
    // 上传本地文件并记录进度。
    abstract suspend fun upload()
    // 通过内容 URI 上传文件。
    abstract suspend fun uploadAndroid10()
    // 下载到缓存目录。
    abstract suspend fun download()
    // 从已有文件长度继续下载。
    abstract suspend fun appendDownload()
    // 通过媒体库工厂选择下载目标。
    abstract suspend fun downloadAndroid10()
    // 从已有媒体记录继续下载。
    abstract suspend fun appendDownloadAndroid10()
}

internal enum class RequestAction(val label: String, val run: suspend Requests.() -> Unit) {
    SendGet("Get请求", Requests::sendGet),
    SendPostForm("发送表单请求", Requests::sendPostForm),
    SendPostJson("发送json对象", Requests::sendPostJson),
    SendPostJsonArray("发送json数组", Requests::sendPostJsonArray),
    XmlConverter("发送/接收 xml数据", Requests::xmlConverter),
    Upload("文件上传", Requests::upload),
    UploadAndroid10("Android 10 文件上传", Requests::uploadAndroid10),
    Download("文件下载", Requests::download),
    AppendDownload("文件断点下载", Requests::appendDownload),
    DownloadAndroid10("Android 10 文件下载", Requests::downloadAndroid10),
    AppendDownloadAndroid10("Android 10 断点下载", Requests::appendDownloadAndroid10),
}
