package rxhttp.wrapper.parse

import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.request
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import rxhttp.wrapper.callback.OutputStreamFactory
import rxhttp.wrapper.callback.download
import rxhttp.wrapper.http.requestOptions
import kotlin.jvm.JvmOverloads

/**
 * - Author: liujingxing
 * - Date: 2026-12-11 18:04:21 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
class StreamParser<T> @JvmOverloads constructor(
    private val factory: OutputStreamFactory<T>,
    private val append: Boolean = false,
) : Parser<T> {
    // 获取可用于续传的已有字节数。
    internal fun offsetSize(): Long = if (append) factory.offsetSize().coerceAtLeast(0) else 0

    // 消费响应并按目标类型返回解析结果。
    override suspend fun onParse(response: HttpResponse): T {
        val offset = response.request.headers[HttpHeaders.Range]?.removePrefix("bytes=")
            ?.substringBefore('-')?.toLongOrNull() ?: 0
        // 只有服务端接受分段请求才调整历史进度。
        val resumedBytes = if (response.status == HttpStatusCode.PartialContent) {
            offset - response.requestOptions.progressOffset
        } else {
            0
        }
        return download(response, factory, offset) { current, total ->
            // 总长未知时保留未知值。
            response.requestOptions.downloadProgress?.report(current - resumedBytes, if (total < 0) total else total - resumedBytes)
        }
    }
}
