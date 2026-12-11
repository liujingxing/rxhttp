package rxhttp

import rxhttp.wrapper.CallFactory
import rxhttp.wrapper.callback.FileOutputStreamFactory
import rxhttp.wrapper.callback.OutputStreamFactory
import rxhttp.wrapper.coroutines.Await
import rxhttp.wrapper.coroutines.CallAwait
import rxhttp.wrapper.coroutines.CallFlow
import rxhttp.wrapper.parse.Parser
import rxhttp.wrapper.parse.SmartParser
import rxhttp.wrapper.parse.StreamParser
import kotlin.reflect.typeOf

fun <T> CallFactory.toAwait(parser: Parser<T>): CallAwait<T> = CallAwait(this, parser)

inline fun <reified T> CallFactory.toAwait(): CallAwait<T> = toAwait(SmartParser.wrap(typeOf<T>()))

fun CallFactory.toAwaitString(): CallAwait<String> = toAwait()

inline fun <reified T> CallFactory.toAwaitList(): CallAwait<MutableList<T>> = toAwait()

fun CallFactory.toDownloadAwait(destPath: String, append: Boolean = false): Await<String> =
    toDownloadAwait(FileOutputStreamFactory(destPath), append)

fun <T> CallFactory.toDownloadAwait(osFactory: OutputStreamFactory<T>, append: Boolean = false): Await<T> =
    toAwait(StreamParser(osFactory, append))

fun <T> CallFactory.toFlow(parser: Parser<T>): CallFlow<T> = CallFlow(this, parser)

inline fun <reified T> CallFactory.toFlow(): CallFlow<T> = toFlow(SmartParser.wrap(typeOf<T>()))

fun CallFactory.toFlowString(): CallFlow<String> = toFlow()

inline fun <reified T> CallFactory.toFlowList(): CallFlow<List<T>> = toFlow()

fun CallFactory.toDownloadFlow(destPath: String, append: Boolean = false): CallFlow<String> =
    toDownloadFlow(FileOutputStreamFactory(destPath), append)

fun <T> CallFactory.toDownloadFlow(osFactory: OutputStreamFactory<T>, append: Boolean = false): CallFlow<T> =
    toFlow(StreamParser(osFactory, append))
