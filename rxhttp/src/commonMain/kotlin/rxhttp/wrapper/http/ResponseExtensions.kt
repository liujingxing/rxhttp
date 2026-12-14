package rxhttp.wrapper.http

import io.ktor.client.HttpClient
import io.ktor.client.call.HttpClientCall
import io.ktor.client.call.replaceResponse
import io.ktor.client.call.save
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.HttpResponseData
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.client.utils.EmptyContent
import io.ktor.http.Headers
import io.ktor.http.HttpProtocolVersion
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.OutgoingContent
import io.ktor.http.isSuccess
import io.ktor.util.date.GMTDate
import io.ktor.utils.io.ByteReadChannel
import io.ktor.utils.io.InternalAPI
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import rxhttp.wrapper.exception.HttpStatusCodeException

/**
 * - Author: liujingxing
 * - Date: 2026-12-11 18:04:21 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */

@OptIn(InternalAPI::class)
internal val HttpResponse.rawBodyChannel: ByteReadChannel
    get() = rawContent

// 使用替代正文保留原响应的元数据。
internal fun HttpResponse.withContent(content: ByteReadChannel): HttpResponse =
    call.replaceResponse { content }.response

// 为缓存命中构建可消费的响应。
@OptIn(InternalAPI::class)
internal suspend fun cacheResponse(
    client: HttpClient,
    request: HttpRequestBuilder,
    status: HttpStatusCode,
    headers: Headers,
    content: ByteReadChannel,
): HttpResponse {
    val builder = HttpRequestBuilder().takeFrom(request)
    // 模拟响应需要可供 Ktor 使用的请求体。
    if (builder.body !is OutgoingContent) builder.setBody(EmptyContent)
    return HttpClientCall(
        client,
        builder.build(),
        HttpResponseData(status, GMTDate(), headers, HttpProtocolVersion.HTTP_1_1, content, currentCoroutineContext() + Job()),
    ).response
}

// 解析前将 HTTP 失败转换成带状态信息的异常。
internal suspend fun HttpResponse.requireSuccessful() {
    // 非成功状态先转换为 HTTP 异常。
    if (!status.isSuccess()) {
        // 304 的长度可能描述缓存资源，不读取正文。
        if (status == HttpStatusCode.NotModified) throw HttpStatusCodeException(this, "")
        val saved = call.save().response
        throw HttpStatusCodeException(saved, saved.bodyAsText())
    }
}

// 按响应声明的字符集还原正文。
internal expect fun decodeText(bytes: ByteArray, charset: String?): String
