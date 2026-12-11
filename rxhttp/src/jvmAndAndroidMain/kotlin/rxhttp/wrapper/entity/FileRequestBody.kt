package rxhttp.wrapper.entity

import java.io.File
import java.io.FileInputStream
import okhttp3.MediaType
import okhttp3.RequestBody
import okio.BufferedSink
import okio.Source
import okio.source
import rxhttp.wrapper.OkHttpCompat
import java.io.IOException
import java.io.InputStream

open class FileRequestBody(
    private val file: File,
    private val skipSize: Long,
    private val mediaType: MediaType?,
) : RequestBody() {
    init {
        require(skipSize >= 0) { "skipSize >= 0 required but it was $skipSize" }
        require(skipSize <= file.length()) {
            "skipSize cannot be larger than the file length. The file length is ${file.length()}, but it was $skipSize"
        }
    }

    override fun contentType(): MediaType? = mediaType

    @Throws(IOException::class)
    override fun contentLength(): Long {
        return file.length() - skipSize
    }

    @Throws(IOException::class)
    override fun writeTo(sink: BufferedSink) {
        var input: InputStream? = null
        var source: Source? = null
        try {
            input = FileInputStream(file)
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
