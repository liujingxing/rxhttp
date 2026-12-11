package rxhttp.wrapper.entity

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import rxhttp.wrapper.utils.length
import okhttp3.MediaType
import okhttp3.RequestBody
import okio.BufferedSink
import okio.Source
import okio.source
import rxhttp.wrapper.OkHttpCompat
import java.io.IOException
import java.io.InputStream

open class UriRequestBody(
    context: Context,
    private val uri: Uri?,
    private val skipSize: Long,
    private val mediaType: MediaType?,
) : RequestBody() {
    private val contentResolver: ContentResolver

    init {
        require(skipSize >= 0) { "skipSize >= 0 required but it was $skipSize" }
        contentResolver = context.contentResolver
    }

    override fun contentType(): MediaType? = mediaType

    @Throws(IOException::class)
    override fun contentLength(): Long {
        val fileLength = uri.length(contentResolver)
        require(skipSize <= 0 || skipSize <= fileLength) {
            "skipSize cannot be larger than the file length. The file length is $fileLength, but it was $skipSize"
        }
        return fileLength - skipSize
    }

    @Throws(IOException::class)
    override fun writeTo(sink: BufferedSink) {
        var input: InputStream? = null
        var source: Source? = null
        try {
            input = contentResolver.openInputStream(uri)!!
            if (skipSize > 0) {
                val skip = input.skip(skipSize)
                require(skip == skipSize) {
                    "Expected to skip $skipSize bytes, actually skipped $skip bytes"
                }
            }
            source = input.source()
            sink.writeAll(source)
        } finally {
            OkHttpCompat.closeQuietly(source, input)
        }
    }
}
