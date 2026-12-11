package com.example.httpsender

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities

/**
 * - Author: liujingxing
 * - Date: 2026-12-14 17:10:26 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
object ExceptionHelper {
    // 查询活动网络是否声明了互联网访问能力。
    fun isNetworkConnected(context: Context?): Boolean {
        // 缺少上下文或系统服务时返回不可用。
        val manager = context?.getSystemService(ConnectivityManager::class.java) ?: return false
        // 没有活动连接时返回不可用。
        val network = manager.activeNetwork ?: return false
        return manager.getNetworkCapabilities(network)
            ?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
    }
}
