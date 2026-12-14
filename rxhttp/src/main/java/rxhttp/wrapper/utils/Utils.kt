@file:JvmName("Utils")
package rxhttp.wrapper.utils

import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.Response
import okio.Buffer
import okio.Source
import rxhttp.wrapper.OkHttpCompat
import rxhttp.wrapper.entity.ParameterizedTypeImpl
import rxhttp.wrapper.parse.Parser
import java.io.Closeable
import java.io.IOException
import java.io.InputStream
import java.io.InterruptedIOException
import java.io.OutputStream
import java.lang.reflect.ParameterizedType
import java.lang.reflect.Type
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.reflect.KClass
import kotlin.reflect.javaType
import kotlin.reflect.typeOf

/**
 * User: ljx
 * Date: 2022/9/22
 * Time: 23:47
 */
// 挂起等待请求或上游结果。
internal suspend fun <T> Call.await(parser: Parser<T>): T {
    return suspendCancellableCoroutine { continuation ->
        // 取消等待时同时终止底层请求，避免连接继续占用资源。
        continuation.invokeOnCancellation {
            cancel()
        }
        enqueue(object : Callback {

            // 解析成功响应并恢复挂起的调用。
            override fun onResponse(call: Call, response: Response) {
                try {
                    continuation.resume(parser.onParse(response))
                } catch (t: Throwable) {
                    continuation.resumeWithException(t)
                }
            }

            // 将网络错误传给等待中的协程。
            override fun onFailure(call: Call, e: IOException) {
                continuation.resumeWithException(e)
            }
        })
    }
}

// 关闭资源并忽略可恢复的关闭异常。
fun Closeable.closeQuietly() {
    try {
        close()
    } catch (rethrown: RuntimeException) {
        throw rethrown
    } catch (_: Exception) {
    }
}

// 在给定时限内尝试丢弃剩余数据。
fun Source.discard(
    timeout: Int,
    timeUnit: TimeUnit,
): Boolean =
    try {
        this.skipAll(timeout, timeUnit)
    } catch (_: IOException) {
        false
    }


// 临时调整截止时间以排空输入流。
@Throws(IOException::class)
internal fun Source.skipAll(
    duration: Int,
    timeUnit: TimeUnit,
): Boolean {
    val nowNs = System.nanoTime()
    val originalDurationNs =
        // 保留调用方已设置的截止时间。
        if (timeout().hasDeadline()) {
            timeout().deadlineNanoTime() - nowNs
        } else {
            Long.MAX_VALUE
        }
    timeout().deadlineNanoTime(nowNs + minOf(originalDurationNs, timeUnit.toNanos(duration.toLong())))
    return try {
        val skipBuffer = Buffer()
        while (read(skipBuffer, 8192) != -1L) {
            skipBuffer.clear()
        }
        true // Success! The source has been exhausted.
    } catch (_: InterruptedIOException) {
        false // We ran out of time before exhausting the source.
    } finally {
        // 原先没有截止时间时清除临时限制。
        if (originalDurationNs == Long.MAX_VALUE) {
            timeout().clearDeadline()
        } else {
            timeout().deadlineNanoTime(nowNs + originalDurationNs)
        }
    }
}

private const val LENGTH_BYTE = 8 * 1024

// 将内容写入目标输出。
@Throws(IOException::class)
internal fun InputStream.writeTo(
    outStream: OutputStream,
    progress: ((Int) -> Unit)? = null
) {
    try {
        val bytes = ByteArray(LENGTH_BYTE)
        var readLength: Int
        // 只写入本轮读到的字节，最后一块可能不足一个缓冲区。
        while (read(bytes, 0, bytes.size).also { readLength = it } != -1) {
            outStream.write(bytes, 0, readLength)
            progress?.invoke(readLength)
        }
    } finally {
        close(this, outStream)
    }
}

// 关闭当前资源及其关联流。
internal fun close(vararg closeables: Closeable?) {
    for (closeable in closeables) {
        // 忽略未创建的资源。
        if (closeable == null) continue
        try {
            closeable.close()
        } catch (_: IOException) {
        }
    }
}

// 判断响应是否仅包含部分内容。
internal fun Response.isPartialContent() = OkHttpCompat.isPartialContent(this)

// 为原始类型绑定泛型实参。
fun KClass<*>.parameterizedBy(vararg typeArguments: Type): ParameterizedType=
    ParameterizedTypeImpl.getParameterized(java, *typeArguments)

// 保留泛型信息并返回Java反射类型。
@OptIn(ExperimentalStdlibApi::class)
inline fun <reified T> javaTypeOf(): Type = typeOf<T>().javaType

internal val Type.wrapType: Type
    get() {
        val type = this
        // 非基本类型无需装箱。
        if (type !is Class<*> || !type.isPrimitive) return type
        return type.kotlin.javaObjectType
    }
