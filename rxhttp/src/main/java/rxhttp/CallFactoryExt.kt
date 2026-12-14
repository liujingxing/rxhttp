package rxhttp

import android.content.Context
import android.net.Uri
import rxhttp.wrapper.CallFactory
import rxhttp.wrapper.ITag
import rxhttp.wrapper.callback.FileOutputStreamFactory
import rxhttp.wrapper.callback.OutputStreamFactory
import rxhttp.wrapper.callback.UriOutputStreamFactory
import rxhttp.wrapper.coroutines.Await
import rxhttp.wrapper.coroutines.CallAwait
import rxhttp.wrapper.coroutines.CallFlow
import rxhttp.wrapper.parse.Parser
import rxhttp.wrapper.parse.SmartParser
import rxhttp.wrapper.parse.StreamParser
import rxhttp.wrapper.utils.javaTypeOf

/**
 * User: ljx
 * Date: 2021/9/18
 * Time: 17:34
 */
// 将请求包装成可挂起等待的任务。
fun <T> CallFactory.toAwait(parser: Parser<T>): CallAwait<T> = CallAwait(this, parser)

// 将请求包装成可挂起等待的任务。
inline fun <reified T> CallFactory.toAwait(): CallAwait<T> = toAwait(SmartParser.wrap(javaTypeOf<T>()))

// 以字符串形式等待响应。
fun CallFactory.toAwaitString(): CallAwait<String> = toAwait()

// 等待并解析泛型列表。
inline fun <reified T> CallFactory.toAwaitList(): CallAwait<MutableList<T>> = toAwait()

// 创建可挂起的下载任务。
fun CallFactory.toDownloadAwait(
    destPath: String,
    append: Boolean = false,
): Await<String> = toDownloadAwait(FileOutputStreamFactory(destPath), append)

// 创建可挂起的下载任务。
fun CallFactory.toDownloadAwait(
    context: Context,
    uri: Uri,
    append: Boolean = false,
): Await<Uri> = toDownloadAwait(UriOutputStreamFactory(context, uri), append)

// 创建可挂起的下载任务。
fun <T> CallFactory.toDownloadAwait(
    osFactory: OutputStreamFactory<T>,
    append: Boolean = false,
): Await<T> {
    // 续传需要通过标签携带偏移量。
    if (append && this is ITag) {
        tag(OutputStreamFactory::class.java, osFactory)
    }
    return toAwait(StreamParser(osFactory))
}


// 将请求转换为冷流。
fun <T> CallFactory.toFlow(parser: Parser<T>): CallFlow<T> = CallFlow(this, parser)

// 将请求转换为冷流。
inline fun <reified T> CallFactory.toFlow(): CallFlow<T> = toFlow(SmartParser.wrap(javaTypeOf<T>()))

// 以流形式返回响应文本。
fun CallFactory.toFlowString(): CallFlow<String> = toFlow()

// 以流形式返回泛型列表。
inline fun <reified T> CallFactory.toFlowList(): CallFlow<List<T>> = toFlow()

/**
 * @param destPath Local storage path
 * @param append is append download
 */
fun CallFactory.toDownloadFlow(
    destPath: String,
    append: Boolean = false,
): CallFlow<String> = toDownloadFlow(FileOutputStreamFactory(destPath), append)

// 创建支持下载的冷流。
fun CallFactory.toDownloadFlow(
    context: Context,
    uri: Uri,
    append: Boolean = false,
): CallFlow<Uri> = toDownloadFlow(UriOutputStreamFactory(context, uri), append)

// 创建支持下载的冷流。
fun <T> CallFactory.toDownloadFlow(
    osFactory: OutputStreamFactory<T>,
    append: Boolean = false,
): CallFlow<T> {
    // 续传需要通过标签携带偏移量。
    if (append && this is ITag) {
        tag(OutputStreamFactory::class.java, osFactory)
    }
    return toFlow(StreamParser(osFactory))
}