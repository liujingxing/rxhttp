package rxhttp.wrapper.utils

import android.content.Context
import android.net.Uri
import io.ktor.http.ContentType

object AndroidBodyUtil {
    @JvmStatic
    fun getMediaTypeByUri(context: Context, uri: Uri): ContentType? =
        context.contentResolver.getType(uri)?.let(ContentType::parse)
            ?: BuildUtil.getMediaType(uri.displayName(context))
}
