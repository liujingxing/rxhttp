package rxhttp

import rxhttp.wrapper.RequestFactory
import rxhttp.wrapper.callback.FileOutputStreamFactory
import rxhttp.wrapper.callback.OutputStreamFactory
import rxhttp.wrapper.coroutines.Await
import rxhttp.wrapper.coroutines.RequestAwait
import rxhttp.wrapper.coroutines.RequestFlow
import rxhttp.wrapper.parse.Parser
import rxhttp.wrapper.parse.SmartParser
import rxhttp.wrapper.parse.StreamParser
import kotlin.reflect.typeOf

/**
 * - Author: liujingxing
 * - Date: 2026-12-11 18:04:21 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */

// 将请求包装成可挂起等待的任务。
fun <T> RequestFactory.toAwait(parser: Parser<T>): RequestAwait<T> = RequestAwait(this, parser)

// 将解析器绑定到可等待的请求。
inline fun <reified T> RequestFactory.toAwait(): RequestAwait<T> = toAwait(SmartParser<T>(typeOf<T>()))

// 以字符串形式等待响应。
fun RequestFactory.toAwaitString(): RequestAwait<String> = toAwait()

// 等待并解析泛型列表。
inline fun <reified T> RequestFactory.toAwaitList(): RequestAwait<MutableList<T>> = toAwait()

// 创建等待下载完成后返回目标的调用。
fun RequestFactory.toDownloadAwait(destPath: String, append: Boolean = false): Await<String> =
    toDownloadAwait(FileOutputStreamFactory(destPath), append)

// 创建等待下载完成后返回目标的调用。
fun <T> RequestFactory.toDownloadAwait(osFactory: OutputStreamFactory<T>, append: Boolean = false): Await<T> =
    toAwait(StreamParser(osFactory, append))

// 将请求转换为冷流。
fun <T> RequestFactory.toFlow(parser: Parser<T>): RequestFlow<T> = RequestFlow(this, parser)

// 创建每次收集重新发起请求的冷流。
inline fun <reified T> RequestFactory.toFlow(): RequestFlow<T> = toFlow(SmartParser<T>(typeOf<T>()))

// 以流形式返回响应文本。
fun RequestFactory.toFlowString(): RequestFlow<String> = toFlow()

// 以流形式返回泛型列表。
inline fun <reified T> RequestFactory.toFlowList(): RequestFlow<List<T>> = toFlow()

// 创建按收集触发的下载流。
fun RequestFactory.toDownloadFlow(destPath: String, append: Boolean = false): RequestFlow<String> =
    toDownloadFlow(FileOutputStreamFactory(destPath), append)

// 创建按收集触发的下载流。
fun <T> RequestFactory.toDownloadFlow(osFactory: OutputStreamFactory<T>, append: Boolean = false): RequestFlow<T> =
    toFlow(StreamParser(osFactory, append))
