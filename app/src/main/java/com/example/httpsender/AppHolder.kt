package com.example.httpsender

import android.app.Application

/**
 * - Author: liujingxing
 * - Date: 2026-12-14 17:10:26 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
class AppHolder : Application() {
    // 保存应用实例并初始化请求配置。
    override fun onCreate() {
        super.onCreate()
        instance = this
        RxHttpManager.init(this)
    }

    companion object {
        private lateinit var instance: AppHolder
        // 返回启动时保存的应用实例。
        fun getInstance(): AppHolder = instance
    }
}
