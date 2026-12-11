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

object BuildUtil {
    @JvmStatic
    fun create(contentType: ContentType?, value: String): OutgoingContent =
        ByteArrayContent(value.encodeToByteArray(), contentType)

    @JvmStatic
    fun create(contentType: ContentType?, value: ByteString): OutgoingContent =
        ByteArrayContent(value.toByteArray(), contentType)

    @JvmStatic
    fun create(contentType: ContentType?, value: ByteArray, offset: Int, byteCount: Int): OutgoingContent {
        require(offset in 0..value.size && byteCount in 0..(value.size - offset)) { "Invalid body byte range" }
        return ByteArrayContent(value.copyOfRange(offset, offset + byteCount), contentType)
    }

    @JvmStatic
    fun getMediaType(filename: String?): ContentType? = filename?.let(ContentType::defaultForFilePath)

    @JvmStatic
    fun fileBody(path: String, contentType: ContentType?): OutgoingContent =
        FileBody(path, 0, contentType ?: getMediaType(path))

    @JvmStatic
    fun part(content: OutgoingContent): PartData = part(null, content)

    @JvmStatic
    fun part(headers: Headers?, content: OutgoingContent): PartData = PartData.BinaryChannelItem(
        { content.readPart() },
        Headers.build {
            if (headers != null) appendAll(headers)
            content.contentType?.let { set(HttpHeaders.ContentType, it.toString()) }
            content.contentLength?.let { set(HttpHeaders.ContentLength, it.toString()) }
        },
    )

    @JvmStatic
    fun part(key: String, filename: String?, content: OutgoingContent): PartData = part(Headers.build {
        val name = quote(key)
        val suffix = if (filename == null) "" else "; filename=${quote(filename)}"
        append(HttpHeaders.ContentDisposition, "form-data; name=$name$suffix")
    }, content)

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
                if (count < 0) break
                channel.writeFully(buffer, 0, count)
            }
        }
    }
}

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

    override suspend fun awaitContent(min: Int): Boolean {
        channel.closedCause?.let { throw it }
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
            if (channel.isClosedForRead) job.cancel() else job.start()
        }
        val ready = channel.awaitContent(min)
        channel.closedCause?.let { throw it }
        return ready
    }

    override fun cancel(cause: Throwable?) {
        channel.cancel(cause)
        producer?.cancel(CancellationException("Multipart part canceled", cause))
    }
}
