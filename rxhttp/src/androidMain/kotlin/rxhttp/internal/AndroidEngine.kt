package rxhttp.internal

import io.ktor.client.HttpClient
import io.ktor.client.engine.android.Android

/**
 * - Author: liujingxing
 * - Date: 2026-12-11 18:04:21 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */

// 使用当前平台的引擎构造客户端。
internal actual fun createDefaultClient(): HttpClient = HttpClient(Android) { configureRxHttp() }
