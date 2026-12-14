package rxhttp.wrapper.entity

import io.ktor.http.ContentType
import io.ktor.http.content.OutgoingContent
import io.ktor.utils.io.ByteWriteChannel
import rxhttp.wrapper.utils.FileBody
import java.io.File

/**
 * - Author: liujingxing
 * - Date: 2026-12-11 18:04:21 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
class FileRequestBody(
    file: File,
    skipSize: Long,
    override val contentType: ContentType?,
) : OutgoingContent.WriteChannelContent() {
    private val delegate = FileBody(file.path, skipSize, contentType)
    override val contentLength: Long? get() = delegate.contentLength
    // 将请求体内容写入发送通道。
    override suspend fun writeTo(channel: ByteWriteChannel) = delegate.writeTo(channel)
}
