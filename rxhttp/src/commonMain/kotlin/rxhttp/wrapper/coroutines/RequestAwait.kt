package rxhttp.wrapper.coroutines

import rxhttp.wrapper.RequestFactory
import rxhttp.wrapper.entity.RxHttpResponse
import rxhttp.wrapper.http.await
import rxhttp.wrapper.parse.Parser
import rxhttp.wrapper.parse.RxHttpResponseParser

/**
 * - Author: liujingxing
 * - Date: 2026-12-11 18:04:21 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
class RequestAwait<T>(
    private val requestFactory: RequestFactory,
    private val parser: Parser<T>,
) : Await<T> {
    // 挂起等待一次调用的解析结果。
    override suspend fun await(): T = requestFactory.await(parser)

    // 为 Await 保留状态码及失败正文。
    fun toAwaitRxHttpResponse(): RequestAwait<RxHttpResponse<T?>> = RequestAwait(requestFactory, RxHttpResponseParser(parser))
}
