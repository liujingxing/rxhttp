package rxhttp

import android.content.Context
import android.net.Uri
import rxhttp.wrapper.CallFactory
import rxhttp.wrapper.callback.UriOutputStreamFactory

fun CallFactory.toDownloadAwait(context: Context, uri: Uri, append: Boolean = false) =
    toDownloadAwait(UriOutputStreamFactory(context, uri), append)

fun CallFactory.toDownloadFlow(context: Context, uri: Uri, append: Boolean = false) =
    toDownloadFlow(UriOutputStreamFactory(context, uri), append)
