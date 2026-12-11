package com.example.httpsender

import android.os.Handler
import android.os.Looper
import android.widget.Toast

/**
 * - Author: liujingxing
 * - Date: 2026-12-14 17:10:26 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
object Tip {
    private val main = Handler(Looper.getMainLooper())
    private var toast: Toast? = null

    // 从应用资源解析提示文案。
    fun show(resId: Int, timeLong: Boolean = false) =
        show(AppHolder.getInstance().getString(resId), timeLong)

    // 替换上一次显示的提示。
    fun show(message: CharSequence?, timeLong: Boolean = false) {
        // 后台调用先切换至主线程。
        if (Looper.myLooper() != Looper.getMainLooper()) {
            main.post { show(message, timeLong) }
            return
        }
        toast?.cancel()
        // 按选项设置提示时长。
        val duration = if (timeLong) Toast.LENGTH_LONG else Toast.LENGTH_SHORT
        toast = Toast.makeText(AppHolder.getInstance(), message, duration).also { it.show() }
    }
}
