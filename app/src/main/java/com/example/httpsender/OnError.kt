package com.example.httpsender

import com.example.httpsender.entity.ErrorInfo
import io.reactivex.rxjava3.functions.Consumer

/**
 * - Author: liujingxing
 * - Date: 2026-12-14 17:10:26 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
fun interface OnError : Consumer<Throwable> {
    // 将异常转换成统一的提示信息。
    override fun accept(throwable: Throwable) = onError(ErrorInfo(throwable))
    // 将错误交给页面处理。
    fun onError(error: ErrorInfo)
}
