package rxhttp.wrapper.parse

import io.ktor.client.statement.HttpResponse

/**
 * Reads the response within the request scope.
 *
 * - Author: liujingxing
 * - Date: 2026-12-11 18:04:21 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
fun interface Parser<T> {
    // 消费响应并按目标类型返回解析结果。
    suspend fun onParse(response: HttpResponse): T
}
