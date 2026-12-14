package com.example.httpsender.entity

import com.example.httpsender.AppHolder
import com.example.httpsender.R
import com.example.httpsender.Tip
import com.example.httpsender.ExceptionHelper
import com.google.gson.JsonSyntaxException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import rxhttp.wrapper.exception.HttpStatusCodeException
import io.ktor.client.plugins.HttpRequestTimeoutException
import rxhttp.wrapper.exception.ParseException
import java.util.concurrent.TimeoutException

/**
 * - Author: liujingxing
 * - Date: 2026-12-14 17:10:26 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
class ErrorInfo(val throwable: Throwable) {
    val errorCode = (throwable as? ParseException)?.errorCode?.toIntOrNull() ?: 0
    // 按异常类型选择文案，未识别时保留原消息。
    val errorMsg = when (throwable) {
        // 解析域名失败时按网络状态选择提示。
        is UnknownHostException -> if (ExceptionHelper.isNetworkConnected(AppHolder.getInstance())) {
            getString(R.string.notify_no_network)
        } else {
            getString(R.string.network_error)
        }
        is ConnectException -> getString(R.string.esky_service_exception)
        // 416 单独提示范围错误，其余状态使用 HTTP 消息。
        is HttpStatusCodeException -> if (throwable.statusCode == 416) {
            "请求范围不符合要求"
        } else {
            throwable.message.orEmpty()
        }
        is JsonSyntaxException -> "数据解析失败,请稍后再试"
        is SocketTimeoutException, is TimeoutException, is HttpRequestTimeoutException ->
            getString(R.string.time_out_please_try_again_later)
        is ParseException -> throwable.message.orEmpty().ifEmpty { throwable.errorCode }
        else -> throwable.message.orEmpty()
    }

    // 使用应用上下文获取资源文案。
    fun getString(id: Int) = AppHolder.getInstance().getString(id)
    // 使用异常消息兜底。
    fun show() = show(throwable.message.orEmpty())
    // 解析备用资源文案。
    fun show(standbyMsg: Int) = show(getString(standbyMsg))
    // 错误文本为空时显示备用文案。
    fun show(standbyMsg: String): Boolean {
        Tip.show(errorMsg.ifEmpty { standbyMsg })
        return true
    }
}
