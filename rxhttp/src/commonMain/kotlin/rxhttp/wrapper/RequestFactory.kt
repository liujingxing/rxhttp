package rxhttp.wrapper

import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.statement.HttpStatement

/**
 * - Author: liujingxing
 * - Date: 2026-12-11 18:04:21 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
fun interface RequestFactory {
    // 在独立的请求副本上应用本次配置，保留原始请求供后续调用。
    fun prepareRequest(block: HttpRequestBuilder.() -> Unit): HttpStatement

    // 无附加配置时沿用请求默认值。
    fun prepareRequest(): HttpStatement = prepareRequest {}
}
