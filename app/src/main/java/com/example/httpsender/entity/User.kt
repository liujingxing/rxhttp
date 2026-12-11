package com.example.httpsender.entity

/**
 * - Author: liujingxing
 * - Date: 2026-12-14 17:10:26 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
class User {
    var token: String? = null

    companion object {
        private val instance by lazy { User() }
        // 复用进程内的用户实例。
        fun get(): User = instance
    }
}
