/**
 * - Author: liujingxing
 * - Date: 2026-12-14 18:37:38 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */

// 两个消费模块共用插件类加载器，避免 Kotlin/Native 构建服务类型冲突。
plugins {
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.multiplatform) apply false
}
