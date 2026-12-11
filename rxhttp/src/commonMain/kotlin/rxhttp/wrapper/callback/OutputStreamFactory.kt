package rxhttp.wrapper.callback

import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsChannel
import io.ktor.client.statement.request
import io.ktor.http.ContentDisposition
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentLength
import io.ktor.http.decodeURLPart
import io.ktor.utils.io.readAvailable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.io.IOException
import kotlinx.io.Sink
import kotlinx.io.buffered
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import rxhttp.wrapper.http.requireSuccessful

abstract class OutputStreamFactory<T> {
    open fun offsetSize(): Long = 0L

    abstract fun openOutputStream(response: HttpResponse, append: Boolean): DownloadSink<T>
}

class DownloadSink<T>(val result: T, val sink: Sink)

class FileOutputStreamFactory(private val localPath: String) : OutputStreamFactory<String>() {
    override fun offsetSize(): Long = SystemFileSystem.metadataOrNull(Path(localPath))?.size ?: 0L

    override fun openOutputStream(response: HttpResponse, append: Boolean): DownloadSink<String> {
        val resolvedName = when {
            localPath.endsWith("%1\$s", ignoreCase = true) -> localPath.dropLast(4) + response.filename()
            localPath.endsWith("%s", ignoreCase = true) -> localPath.dropLast(2) + response.filename()
            else -> localPath
        }
        val path = Path(resolvedName)
        path.parent?.let { SystemFileSystem.createDirectories(it) }
        val sink = SystemFileSystem.sink(path, append).buffered()
        return try {
            DownloadSink(SystemFileSystem.resolve(path).toString(), sink)
        } catch (failure: Throwable) {
            sink.close()
            throw failure
        }
    }
}

internal suspend fun <T> download(
    response: HttpResponse,
    factory: OutputStreamFactory<T>,
    offset: Long,
    progress: suspend (current: Long, total: Long) -> Unit = { _, _ -> },
): T {
    response.requireSuccessful()
    val range = response.headers[HttpHeaders.ContentRange]
    val contentLength = response.contentLength()?.takeIf { it >= 0L }
    val partial = response.status == HttpStatusCode.PartialContent
    val endRequested = response.request.headers[HttpHeaders.Range]
        ?.substringAfter('-')?.toLongOrNull()
    val rangeLength = if (partial) {
        verifyContentRange(range, offset, endRequested, contentLength)
    } else {
        null
    }
    val start = if (partial) offset else 0L
    val expectedLength = rangeLength ?: contentLength
    val total = expectedLength?.let { start + it } ?: -1L
    val target = withContext(NonCancellable + Dispatchers.IO) {
        if (start > 0L && factory.offsetSize() != start) {
            throw IOException("Download destination changed after requesting a range")
        }
        factory.openOutputStream(response, append = start > 0L)
    }
    try {
        currentCoroutineContext().ensureActive()
        val channel = response.bodyAsChannel()
        var current = start
        if (start > 0) progress(start, total)
        val chunk = ByteArray(8192)
        while (true) {
            val count = channel.readAvailable(chunk)
            channel.closedCause?.let { throw it }
            if (count == -1) break
            if (count == 0) continue
            current += count
            if (total >= 0L && current > total) throw IOException("Download exceeded its declared length")
            withContext(Dispatchers.IO) { target.sink.write(chunk, 0, count) }
            progress(current, total)
        }
        if (total >= 0L && current != total) throw IOException("Download ended before its declared length")
        withContext(Dispatchers.IO) { target.sink.flush() }
        if (total < 0L || current == start) progress(current, current)
        return target.result
    } finally {
        withContext(NonCancellable + Dispatchers.IO) { target.sink.close() }
    }
}

private val contentRange = Regex("""bytes (\d+)-(\d+)/(\d+|\*)""", RegexOption.IGNORE_CASE)

private fun verifyContentRange(header: String?, offset: Long, requestedEnd: Long?, length: Long?): Long {
    val match = header?.let(contentRange::matchEntire)
    val start = match?.groupValues?.get(1)?.toLongOrNull()
    val end = match?.groupValues?.get(2)?.toLongOrNull()
    val fullLength = match?.groupValues?.get(3)?.toLongOrNull()
    val expectedEnd = fullLength?.minus(1)?.let { minOf(requestedEnd ?: it, it) } ?: requestedEnd
    if (start == null || end == null || start != offset || end < start || end == Long.MAX_VALUE ||
        (expectedEnd != null && end != expectedEnd)
    ) {
        throw IOException("Invalid Content-Range for download offset $offset")
    }
    val actualLength = end - start + 1
    if (length != null && length != actualLength) throw IOException("Content-Length disagrees with Content-Range")
    return actualLength
}

private fun HttpResponse.filename(): String {
    val disposition = headers[HttpHeaders.ContentDisposition]?.let {
        runCatching { ContentDisposition.parse(it) }.getOrNull()
    }
    val extended = disposition?.parameter(ContentDisposition.Parameters.FileNameAsterisk)
        ?.split('\'', limit = 3)
        ?.takeIf { it.size == 3 && it[0].equals("UTF-8", ignoreCase = true) }
        ?.get(2)
        ?.let { runCatching { it.decodeURLPart() }.getOrNull() }
    val plain = disposition?.parameter(ContentDisposition.Parameters.FileName)
    val fromUrl = request.url.segments.lastOrNull()
    return sequenceOf(extended, plain, fromUrl).filterNotNull().map { candidate ->
        candidate.substringAfterLast('/').substringAfterLast('\\').trim()
    }.firstOrNull { it.isNotEmpty() && it != "." && it != ".." && it.none { char -> char.isISOControl() } }
        ?: "download"
}
