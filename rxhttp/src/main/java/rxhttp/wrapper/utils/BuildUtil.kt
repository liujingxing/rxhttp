package rxhttp.wrapper.utils

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import okhttp3.FormBody
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.Request
import okhttp3.RequestBody
import rxhttp.wrapper.entity.KeyValuePair
import rxhttp.wrapper.param.IRequest
import java.net.URLConnection
import java.util.regex.Pattern

open class BuildUtil {
    companion object {
        private val PATH_TRAVERSAL = Pattern.compile("(.*/)?(\\.|%2e|%2E){1,2}(/.*)?")

        @JvmStatic
        fun buildRequest(r: IRequest, builder: Request.Builder): Request {
            builder.url(r.httpUrl).method(r.method.name, r.buildRequestBody())
            r.headers?.let { builder.headers(it) }
            return builder.build()
        }

        @JvmStatic
        fun buildFormBody(pairs: List<KeyValuePair>?): RequestBody {
            val builder = FormBody.Builder()
            if (pairs != null) for (pair in pairs) {
                val value = pair.value ?: continue
                val name = pair.key!!
                if (pair.isEncoded) builder.addEncoded(name, value.toString())
                else builder.add(name, value.toString())
            }
            return builder.build()
        }

        @JvmStatic
        fun buildMultipartBody(
            multiType: MediaType?, pairs: List<KeyValuePair>?, partList: List<MultipartBody.Part>?,
        ): RequestBody {
            val builder = MultipartBody.Builder().setType(multiType!!)
            if (pairs != null) for (pair in pairs) {
                val value = pair.value ?: continue
                builder.addFormDataPart(pair.key!!, value.toString())
            }
            if (partList != null) for (part in partList) builder.addPart(part)
            return builder.build()
        }

        @JvmStatic
        fun getHttpUrl(url: String, queryList: List<KeyValuePair>?, paths: List<KeyValuePair>?): HttpUrl {
            var address = url
            if (paths != null) for (path in paths) {
                val name = path.key
                val value = requireNotNull(path.value) { "Path parameter \"$name\" value must not be null." }
                val replacement = value.toString().canonicalizeForPath(path.isEncoded)
                val newUrl = address.replace("{$name}", replacement)
                require(!PATH_TRAVERSAL.matcher(newUrl).matches()) {
                    "Path parameters shouldn't perform path traversal ('.' or '..'): $name is $value"
                }
                address = newUrl
            }
            val httpUrl = address.toHttpUrl()
            if (queryList.isNullOrEmpty()) return httpUrl
            val builder = httpUrl.newBuilder()
            for (pair in queryList) {
                val name = pair.key!!
                val value = pair.value?.toString()
                if (pair.isEncoded) builder.addEncodedQueryParameter(name, value)
                else builder.addQueryParameter(name, value)
            }
            return builder.build()
        }

        @JvmStatic
        fun getMediaType(filename: String?): MediaType? {
            if (filename == null) return null
            val suffix = filename.substring(filename.lastIndexOf(".") + 1)
            return URLConnection.guessContentTypeFromName(suffix)?.toMediaTypeOrNull()
        }

        @JvmStatic
        fun getMediaTypeByUri(context: Context, uri: Uri): MediaType? {
            if (uri.scheme!!.equals(ContentResolver.SCHEME_FILE)) return getMediaType(uri.lastPathSegment)
            return context.contentResolver.getType(uri)?.toMediaTypeOrNull()
        }
    }
}
