package rxhttp.internal

import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.serialization.kotlinx.json.json

/**
 * - Author: liujingxing
 * - Date: 2026-12-11 18:04:21 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */

// 使用当前平台的引擎构造客户端。
internal expect fun createDefaultClient(): HttpClient

// 安装 RxHttp 所需的客户端配置。
internal fun HttpClientConfig<*>.configureRxHttp() {
    // 保留旧版连接和空闲时限，整次请求不额外设限。Darwin 忽略连接超时。
    install(HttpTimeout) {
        connectTimeoutMillis = 10_000
        socketTimeoutMillis = 10_000
    }
    install(ContentNegotiation) { json() }
}
