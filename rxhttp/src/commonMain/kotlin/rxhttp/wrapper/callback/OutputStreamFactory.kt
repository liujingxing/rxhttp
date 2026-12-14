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

/**
 * - Author: liujingxing
 * - Date: 2026-12-11 18:04:21 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
abstract class OutputStreamFactory<T> {
    // 获取可用于续传的已有字节数。
    open fun offsetSize(): Long = 0L

    // 根据追加或覆盖模式打开下载目标。
    abstract fun openOutputStream(response: HttpResponse, append: Boolean): DownloadSink<T>
}

class DownloadSink<T>(val result: T, val sink: Sink)

class FileOutputStreamFactory(private val localPath: String) : OutputStreamFactory<String>() {
    // 获取可用于续传的已有字节数。
    override fun offsetSize(): Long = SystemFileSystem.metadataOrNull(Path(localPath))?.size ?: 0L

    // 根据追加或覆盖模式打开下载目标。
    override fun openOutputStream(response: HttpResponse, append: Boolean): DownloadSink<String> {
        // 按目标路径和响应文件名确定最终位置。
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

// 核对区间和长度，再将响应流写入目标。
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
    // 仅对分段响应校验区间。
    val rangeLength = if (partial) {
        verifyContentRange(range, offset, endRequested, contentLength)
    } else {
        null
    }
    // 服务端返回完整正文时从头覆盖。
    val start = if (partial) offset else 0L
    val expectedLength = rangeLength ?: contentLength
    val total = expectedLength?.let { start + it } ?: -1L
    val target = withContext(NonCancellable + Dispatchers.IO) {
        // 本地长度变化时禁止在错误位置追加。
        if (start > 0L && factory.offsetSize() != start) {
            throw IOException("Download destination changed after requesting a range")
        }
        factory.openOutputStream(response, append = start > 0L)
    }
    try {
        currentCoroutineContext().ensureActive()
        val channel = response.bodyAsChannel()
        var current = start
        // 恢复传输前先报告已有字节。
        if (start > 0) progress(start, total)
        val chunk = ByteArray(8192)
        while (true) {
            val count = channel.readAvailable(chunk)
            channel.closedCause?.let { throw it }
            // 没有剩余正文时结束复制。
            if (count == -1) break
            // 临时无数据时等待下一次读取。
            if (count == 0) continue
            current += count
            // 拒绝超出声明长度的内容。
            if (total >= 0L && current > total) throw IOException("Download exceeded its declared length")
            withContext(Dispatchers.IO) { target.sink.write(chunk, 0, count) }
            progress(current, total)
        }
        // 已知长度下提前结束表示文件不完整。
        if (total >= 0L && current != total) throw IOException("Download ended before its declared length")
        withContext(Dispatchers.IO) { target.sink.flush() }
        // 总长未知或空文件也需要最终进度。
        if (total < 0L || current == start) progress(current, current)
        return target.result
    } finally {
        withContext(NonCancellable + Dispatchers.IO) { target.sink.close() }
    }
}

private val contentRange = Regex("""bytes (\d+)-(\d+)/(\d+|\*)""", RegexOption.IGNORE_CASE)

// 校验服务器返回的字节区间并计算有效长度。
private fun verifyContentRange(header: String?, offset: Long, requestedEnd: Long?, length: Long?): Long {
    val match = header?.let(contentRange::matchEntire)
    val start = match?.groupValues?.get(1)?.toLongOrNull()
    val end = match?.groupValues?.get(2)?.toLongOrNull()
    val fullLength = match?.groupValues?.get(3)?.toLongOrNull()
    val expectedEnd = fullLength?.minus(1)?.let { minOf(requestedEnd ?: it, it) } ?: requestedEnd
    // 拒绝缺失、越界或起点不匹配的区间。
    if (start == null || end == null || start != offset || end < start || end == Long.MAX_VALUE ||
        (expectedEnd != null && end != expectedEnd)
    ) {
        throw IOException("Invalid Content-Range for download offset $offset")
    }
    val actualLength = end - start + 1
    // 区间长度与响应声明必须一致。
    if (length != null && length != actualLength) throw IOException("Content-Length disagrees with Content-Range")
    return actualLength
}

// 从响应信息提取下载文件名。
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
