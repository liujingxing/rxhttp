package rxhttp.wrapper.callback

import android.content.Context
import android.net.Uri
import io.ktor.client.statement.HttpResponse
import kotlinx.io.asSink
import kotlinx.io.buffered
import rxhttp.wrapper.utils.length
import java.io.FileNotFoundException

abstract class UriFactory(val context: Context) : OutputStreamFactory<Uri>() {
    @Throws(java.io.IOException::class)
    abstract fun insert(response: HttpResponse): Uri

    open fun query(): Uri? = null

    override fun offsetSize(): Long = query().length(context)

    final override fun openOutputStream(response: HttpResponse, append: Boolean): DownloadSink<Uri> =
        openUri(context, insert(response), append)
}

class UriOutputStreamFactory(private val context: Context, private val uri: Uri) : OutputStreamFactory<Uri>() {
    override fun offsetSize(): Long = uri.length(context)

    override fun openOutputStream(response: HttpResponse, append: Boolean): DownloadSink<Uri> =
        openUri(context, uri, append)
}

private fun openUri(context: Context, uri: Uri, append: Boolean): DownloadSink<Uri> {
    val stream = context.contentResolver.openOutputStream(uri, if (append) "wa" else "wt")
        ?: throw FileNotFoundException("Could not open $uri for writing")
    return DownloadSink(uri, stream.asSink().buffered())
}
