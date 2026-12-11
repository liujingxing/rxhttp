package rxhttp.wrapper.entity

import android.content.Context
import android.net.Uri
import io.ktor.http.ContentType
import io.ktor.http.content.OutgoingContent
import io.ktor.utils.io.ByteWriteChannel
import io.ktor.utils.io.writeFully
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import rxhttp.wrapper.utils.length
import java.io.IOException

class UriRequestBody(
    private val context: Context,
    private val uri: Uri,
    private val skipSize: Long,
    override val contentType: ContentType?,
) : OutgoingContent.WriteChannelContent() {
    override val contentLength: Long?
        get() = uri.length(context).takeIf { it > 0 }?.let { (it - skipSize).coerceAtLeast(0) }

    override suspend fun writeTo(channel: ByteWriteChannel) = withContext(Dispatchers.IO) {
        require(skipSize >= 0)
        val input = context.contentResolver.openInputStream(uri) ?: throw IOException("Cannot open $uri")
        input.use {
            var remaining = skipSize
            while (remaining > 0) {
                val skipped = it.skip(remaining)
                if (skipped > 0) remaining -= skipped
                else if (it.read() == -1) throw IOException("Upload offset exceeds source size")
                else remaining--
            }
            val buffer = ByteArray(8192)
            while (true) {
                val count = it.read(buffer)
                if (count < 0) break
                channel.writeFully(buffer, 0, count)
            }
        }
    }
}
