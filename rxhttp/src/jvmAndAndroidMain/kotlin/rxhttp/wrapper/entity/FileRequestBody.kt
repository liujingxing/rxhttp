package rxhttp.wrapper.entity

import io.ktor.http.ContentType
import io.ktor.http.content.OutgoingContent
import io.ktor.utils.io.ByteWriteChannel
import rxhttp.wrapper.utils.FileBody
import java.io.File
import kotlin.jvm.JvmOverloads

class FileRequestBody(
    file: File,
    skipSize: Long,
    override val contentType: ContentType?,
) : OutgoingContent.WriteChannelContent() {
    private val delegate = FileBody(file.path, skipSize, contentType)
    override val contentLength: Long? get() = delegate.contentLength
    override suspend fun writeTo(channel: ByteWriteChannel) = delegate.writeTo(channel)
}

class UpFile @JvmOverloads constructor(
    val key: String,
    val file: File,
    val filename: String? = file.name,
    val skipSize: Long = 0,
) {
    constructor(key: String, path: String) : this(key, File(path))
}
