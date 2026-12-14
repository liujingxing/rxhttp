package rxhttp.wrapper.utils

import io.ktor.http.ContentType
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.http.content.ByteArrayContent
import io.ktor.http.content.OutgoingContent
import io.ktor.http.content.PartData
import io.ktor.http.defaultForFilePath
import io.ktor.utils.io.ByteChannel
import io.ktor.utils.io.ByteReadChannel
import io.ktor.utils.io.ByteWriteChannel
import io.ktor.utils.io.writeFully
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.io.IOException
import kotlinx.io.buffered
import kotlinx.io.bytestring.ByteString
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlin.concurrent.Volatile
import kotlin.jvm.JvmStatic

/**
 * - Author: liujingxing
 * - Date: 2026-12-11 18:04:21 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
object BuildUtil {
    // 将输入内容包装为带媒体类型的 Ktor 正文。
    @JvmStatic
    fun create(contentType: ContentType?, value: String): OutgoingContent =
        ByteArrayContent(value.encodeToByteArray(), contentType)

    // 将输入内容包装为带媒体类型的 Ktor 正文。
    @JvmStatic
    fun create(contentType: ContentType?, value: ByteString): OutgoingContent =
        ByteArrayContent(value.toByteArray(), contentType)

    // 将输入内容包装为带媒体类型的 Ktor 正文。
    @JvmStatic
    fun create(contentType: ContentType?, value: ByteArray, offset: Int, byteCount: Int): OutgoingContent {
        require(offset in 0..value.size && byteCount in 0..(value.size - offset)) { "Invalid body byte range" }
        return ByteArrayContent(value.copyOfRange(offset, offset + byteCount), contentType)
    }

    // 根据文件名推断请求媒体类型。
    @JvmStatic
    fun getMediaType(filename: String?): ContentType? = filename?.let(ContentType::defaultForFilePath)

    // 创建按需读取的文件上传正文。
    @JvmStatic
    fun fileBody(path: String, contentType: ContentType?): OutgoingContent =
        FileBody(path, 0, contentType ?: getMediaType(path))

    // 构造包含字段信息和内容的表单分片。
    @JvmStatic
    fun part(content: OutgoingContent): PartData = part(null, content)

    // 构造包含字段信息和内容的表单分片。
    @JvmStatic
    fun part(headers: Headers?, content: OutgoingContent): PartData = PartData.BinaryChannelItem(
        { content.readPart() },
        Headers.build {
            // 仅合并调用方提供的额外请求头。
            if (headers != null) appendAll(headers)
            content.contentType?.let { set(HttpHeaders.ContentType, it.toString()) }
            content.contentLength?.let { set(HttpHeaders.ContentLength, it.toString()) }
        },
    )

    // 构造包含字段信息和内容的表单分片。
    @JvmStatic
    fun part(key: String, filename: String?, content: OutgoingContent): PartData = part(Headers.build {
        val name = quote(key)
        // 普通表单字段不携带文件名。
        val suffix = if (filename == null) "" else "; filename=${quote(filename)}"
        append(HttpHeaders.ContentDisposition, "form-data; name=$name$suffix")
    }, content)

    // 转义表单名称以安全写入分片头。
    private fun quote(value: String): String = "\"" + value.replace("\r", "%0D")
        .replace("\n", "%0A").replace("\"", "%22") + "\""
}

internal class FileBody(
    path: String,
    private val skip: Long,
    override val contentType: ContentType?,
) : OutgoingContent.WriteChannelContent() {
    private val path = Path(path)
    override val contentLength: Long?
        get() = SystemFileSystem.metadataOrNull(path)?.size?.let { (it - skip).coerceAtLeast(0) }

    // 将请求体内容写入发送通道。
    override suspend fun writeTo(channel: ByteWriteChannel) = withContext(Dispatchers.IO) {
        require(skip >= 0)
        SystemFileSystem.source(path).buffered().use { source ->
            var remaining = skip
            while (remaining > 0L) {
                currentCoroutineContext().ensureActive()
                val chunk = minOf(remaining, 65_536L)
                source.skip(chunk)
                remaining -= chunk
            }
            val buffer = ByteArray(8192)
            while (true) {
                currentCoroutineContext().ensureActive()
                val count = source.readAtMostTo(buffer)
                // 文件读完后停止写入。
                if (count < 0) break
                channel.writeFully(buffer, 0, count)
            }
        }
    }
}

// 为分片提供按需启动的读取通道。
private fun OutgoingContent.readPart(): ByteReadChannel = when (this) {
    is OutgoingContent.ByteArrayContent -> ByteReadChannel(bytes())
    is OutgoingContent.ReadChannelContent -> readFrom()
    is OutgoingContent.WriteChannelContent -> MultipartPartChannel(this)
    is OutgoingContent.ContentWrapper -> delegate().readPart()
    is OutgoingContent.NoContent -> ByteReadChannel.Empty
    else -> throw IOException("Unsupported multipart body type")
}

private class MultipartPartChannel(
    private val content: OutgoingContent.WriteChannelContent,
    private val channel: ByteChannel = ByteChannel(autoFlush = true),
) : ByteReadChannel by channel {
    @Volatile
    private var producer: Job? = null

    // Ktor's multipart copier checks this property before reading its buffer.
    // Surface producer failure there as well as in awaitContent to avoid sending a truncated part.
    override val isClosedForRead: Boolean
        get() {
            channel.closedCause?.let { throw it }
            return channel.isClosedForRead
        }

    // 等待通道提供指定数量的数据或到达末尾。
    override suspend fun awaitContent(min: Int): Boolean {
        channel.closedCause?.let { throw it }
        // 首次读取时才启动上传生产者。
        if (producer == null) {
            val job = CoroutineScope(currentCoroutineContext()).launch(start = CoroutineStart.LAZY) {
                try {
                    content.writeTo(channel)
                    channel.flushAndClose()
                } catch (failure: Throwable) {
                    channel.cancel(failure)
                }
            }
            producer = job
            // 读取方已关闭时避免启动多余任务。
            if (channel.isClosedForRead) job.cancel() else job.start()
        }
        val ready = channel.awaitContent(min)
        channel.closedCause?.let { throw it }
        return ready
    }

    // 终止当前传输并通知相关协程。
    override fun cancel(cause: Throwable?) {
        channel.cancel(cause)
        producer?.cancel(CancellationException("Multipart part canceled", cause))
    }
}
