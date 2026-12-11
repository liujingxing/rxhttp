package com.example.httpsender.utils

import android.content.Context
import com.example.httpsender.AppHolder

/**
 * - Author: liujingxing
 * - Date: 2026-12-14 17:10:26 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
object Preferences {
    private val prefs by lazy {
        val app = AppHolder.getInstance()
        app.getSharedPreferences("${app.packageName}_preferences", Context.MODE_PRIVATE)
    }

    // 创建偏好编辑器。
    fun getEditor() = prefs.edit()
    // 读取对应类型的偏好值，键不存在时使用默认值。
    fun getValue(key: String, default: String?) = prefs.getString(key, default)
    // 读取对应类型的偏好值，键不存在时使用默认值。
    fun getValue(key: String, default: Int) = prefs.getInt(key, default)
    // 读取对应类型的偏好值，键不存在时使用默认值。
    fun getValue(key: String, default: Boolean) = prefs.getBoolean(key, default)
    // 读取对应类型的偏好值，键不存在时使用默认值。
    fun getValue(key: String, default: Long) = prefs.getLong(key, default)
    // 读取浮点偏好值，缺失时返回默认值。
    fun getFloat(key: String, default: Float) = prefs.getFloat(key, default)
    // 同步提交对应类型的偏好值。
    fun setValue(key: String, value: String?) { getEditor().putString(key, value).commit() }
    // 同步提交对应类型的偏好值。
    fun setValue(key: String, value: Int) { getEditor().putInt(key, value).commit() }
    // 同步提交对应类型的偏好值。
    fun setValue(key: String, value: Boolean) { getEditor().putBoolean(key, value).commit() }
    // 同步提交对应类型的偏好值。
    fun setValue(key: String, value: Long) { getEditor().putLong(key, value).commit() }
    // 同步保存浮点偏好值。
    fun setFloat(key: String, value: Float) { getEditor().putFloat(key, value).commit() }
}
