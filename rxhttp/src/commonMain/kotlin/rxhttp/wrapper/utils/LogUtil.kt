package rxhttp.wrapper.utils

import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import java.io.EOFException
import java.io.IOException
import java.nio.charset.Charset
import okhttp3.Call
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.Headers
import okhttp3.HttpUrl
import okhttp3.MediaType
import okhttp3.MultipartBody
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.Response
import okhttp3.ResponseBody
import okio.Buffer
import rxhttp.Platform
import rxhttp.RxHttpPlugins
import rxhttp.wrapper.OkHttpCompat
import rxhttp.wrapper.entity.FileRequestBody
import rxhttp.wrapper.entity.UriRequestBody
import rxhttp.wrapper.exception.ProxyException
import rxhttp.wrapper.progress.ProgressRequestBody
import rxhttp.internal.userAgent

open class LogUtil {
    companion object {
        private const val TAG = "RxHttp"
        private const val TAG_RXJAVA = "RxHttp-RxJava"
        private var isDebug = false
        private var isSegmentPrint = false
        private var indentSpaces = -1

        @JvmStatic
        fun setDebug(debug: Boolean, segmentPrint: Boolean, indentSpaces: Int) {
            isDebug = debug
            isSegmentPrint = segmentPrint
            Companion.indentSpaces = indentSpaces
        }

        @JvmStatic
        fun isDebug(): Boolean {
            return isDebug
        }

        @JvmStatic
        fun isSegmentPrint(): Boolean {
            return isSegmentPrint
        }

        //Print RxJava Throwable
        @JvmStatic
        fun logRxJavaError(throwable: Throwable) {
            if (!isDebug) return
            val throwableName = throwable.javaClass.name
            if (throwableName.equals("io.reactivex.rxjava3.exceptions.OnErrorNotImplementedException")
                || throwableName.equals("io.reactivex.exceptions.OnErrorNotImplementedException")) {
                return
            }
            Platform.get().loge(TAG_RXJAVA, throwable)
        }

        //Print message and throwable
        @JvmStatic
        fun log(message: String, throwable: Throwable) {
            if (!isDebug) return
            Platform.get().loge(TAG, message, throwable)
        }

        @JvmStatic
        fun logCall(call: Call?, e: Throwable) {
            if (!isDebug) return
            val throwable = if (call != null) ProxyException(call.request(), e) else e
            Platform.get().loge(TAG, throwable)
        }

        @JvmStatic
        fun log(throwable: Throwable) {
            if (!isDebug) return
            Platform.get().loge(TAG, throwable)
        }


        @JvmStatic
        fun log(msg: String) {
            if (!isDebug()) return
            Platform.get().loge(TAG, msg)
        }

        //Print Request
        @JvmStatic
        fun log(userRequest: Request, cookieJar: CookieJar) {
            if (!isDebug) return
            try {
                val requestBuilder = userRequest.newBuilder()
                val builder = StringBuilder("<------ ")
                    .append(userAgent).append(" ")
                    .append(OkHttpCompat.getOkHttpUserAgent())
                    .append(" request start ------>\n")
                    .append(userRequest.method)
                    .append(" ").append(userRequest.url)
                val body = userRequest.body
                if (body != null) {
                    val contentType = body.contentType()
                    if (contentType != null) {
                        requestBuilder.header("Content-Type", contentType.toString())
                    }
                    val contentLength = body.contentLength()
                    if (contentLength != -1L) {
                        requestBuilder.header("Content-Length", contentLength.toString())
                        requestBuilder.removeHeader("Transfer-Encoding")
                    } else {
                        requestBuilder.header("Transfer-Encoding", "chunked")
                        requestBuilder.removeHeader("Content-Length")
                    }
                }

                if (userRequest.header("Host") == null) {
                    requestBuilder.header("Host", hostHeader(userRequest.url))
                }

                if (userRequest.header("Connection") == null) {
                    requestBuilder.header("Connection", "Keep-Alive")
                }

                // If we add an "Accept-Encoding: gzip" header field we're responsible for also decompressing
                // the transfer stream.
                if (userRequest.header("Accept-Encoding") == null
                    && userRequest.header("Range") == null) {
                    requestBuilder.header("Accept-Encoding", "gzip")
                }
                val cookies = cookieJar.loadForRequest(userRequest.url)
                if (!cookies.isEmpty()) {
                    requestBuilder.header("Cookie", cookieHeader(cookies))
                }
                if (userRequest.header("User-Agent") == null) {
                    requestBuilder.header("User-Agent", OkHttpCompat.getOkHttpUserAgent())
                }
                builder.append("\n").append(readHeaders(requestBuilder.build().headers))
                if (body != null) {
                    builder.append("\n")
                    if (bodyHasUnknownEncoding(userRequest.headers)) {
                        builder.append("(binary ")
                            .append(body.contentLength())
                            .append("-byte encoded body omitted)")
                    } else {
                        builder.append(formattingJson(requestBody2Str(body), indentSpaces))
                    }
                }
                Platform.get().logd(TAG, builder.toString())
            } catch (e: Throwable) {
                Platform.get().loge(TAG, ProxyException("Request start log printing failed", e))
            }
        }

        //Print Response
        @JvmStatic
        fun log(response: Response, logTime: LogTime) {
            if (!isDebug) return
            try {
                val responseBody: ResponseBody? = response.body
                val request = response.request
                val requestCostMs = logTime.tookMs()
                var readBodyCostMs = 0L
                val result: String
                if (!promisesBody(response) || responseBody == null) {
                    result = "No Response Body"
                } else if (bodyHasUnknownEncoding(response.headers)) {
                    result = "(binary " + responseBody.contentLength() + "-byte encoded body omitted)"
                } else if (!printBody(responseBody)) {
                    result = "(binary " + responseBody.contentLength() + "-byte non-text body omitted)"
                } else {
                    result = formattingJson(response2Str(response), indentSpaces)
                    readBodyCostMs = logTime.tookMs() - requestCostMs
                }
                val builder = StringBuilder("<------ ")
                    .append(userAgent).append(" ")
                    .append(OkHttpCompat.getOkHttpUserAgent())
                    .append(" request end ------>\n")
                    .append(request.method).append(" ").append(request.url)
                    .append("\n\n").append(response.protocol).append(" ")
                    .append(response.code).append(" ").append(response.message)
                    .append(" ").append(requestCostMs).append("ms")
                    .append(if (readBodyCostMs > 0) " " + readBodyCostMs + "ms" else "")
                    .append("\n").append(readHeaders(response.headers))
                    .append("\n").append(result)
                Platform.get().logi(TAG, builder.toString())
            } catch (e: Throwable) {
                Platform.get().loge(TAG, ProxyException("Request end log printing failed", e))
            }
        }

        private fun requestBody2Str(original: RequestBody): String {
            val body = if (original is ProgressRequestBody) original.requestBody else original
            if (body is MultipartBody) {
                return multipartBody2Str(body)
            }
            var contentLength = -1L
            try {
                contentLength = body.contentLength()
            } catch (e: IOException) {
                e.printStackTrace()
            }
            if (body is FileRequestBody) {
                return "(binary " + contentLength + "-byte file body omitted)"
            } else if (body is UriRequestBody) {
                return "(binary " + contentLength + "-byte uri body omitted)"
            } else if (versionGte3140() && body.isDuplex()) {
                return "(binary " + contentLength + "-byte duplex body omitted)"
            } else if (versionGte3140() && body.isOneShot()) {
                return "(binary " + contentLength + "-byte one-shot body omitted)"
            } else {
                val buffer = Buffer()
                body.writeTo(buffer)
                if (!isProbablyUtf8(buffer)) {
                    return "(binary " + body.contentLength() + "-byte body omitted)"
                } else {
                    return buffer.readString(getCharset(body))
                }
            }
        }

        private fun multipartBody2Str(multipartBody: MultipartBody): String {
            val sink = Buffer()
            for (part in multipartBody.parts) {
                val body = part.body
                sink.writeUtf8("--").writeUtf8(multipartBody.boundary).writeUtf8("\r\n")
                part.headers?.let { headers ->
                    for (i in 0 until headers.size) {
                        sink.writeUtf8(headers.name(i)).writeUtf8(": ").writeUtf8(headers.value(i)).writeUtf8("\r\n")
                    }
                }
                body.contentType()?.let { sink.writeUtf8("Content-Type: ").writeUtf8(it.toString()).writeUtf8("\r\n") }
                var length = -1L
                try {
                    length = body.contentLength()
                } catch (e: IOException) {
                    e.printStackTrace()
                }
                sink.writeUtf8("Content-Length: ").writeDecimalLong(length).writeUtf8("\r\n")
                when {
                    body is MultipartBody -> sink.writeUtf8("\r\n").writeUtf8(multipartBody2Str(body))
                    body is FileRequestBody -> sink.writeUtf8("(binary $length-byte file body omitted)")
                    body is UriRequestBody -> sink.writeUtf8("(binary $length-byte uri body omitted)")
                    versionGte3140() && body.isDuplex() -> sink.writeUtf8("(binary $length-byte duplex body omitted)")
                    versionGte3140() && body.isOneShot() -> sink.writeUtf8("(binary $length-byte one-shot body omitted)")
                    length > 1024 -> sink.writeUtf8("(binary $length-byte body omitted)")
                    else -> try {
                        body.writeTo(sink)
                    } catch (e: IOException) {
                        e.printStackTrace()
                    }
                }
                if (length > 0) sink.writeUtf8("\r\n")
                sink.writeUtf8("\r\n")
            }
            sink.writeUtf8("--").writeUtf8(multipartBody.boundary).writeUtf8("--")
            return sink.readString(getCharset(multipartBody))
        }

        private fun versionGte3140() = OkHttpCompat.okHttpVersionCompare("3.14.0") >= 0

        private fun response2Str(response: Response): String {
            val body = response.body
            val decode = OkHttpCompat.needDecodeResult(response)
            val source = body.source()
            source.request(Long.MAX_VALUE)
            val buffer = source.buffer
            if (!isProbablyUtf8(buffer)) return "(binary " + buffer.size + "-byte body omitted)"
            val result = buffer.clone().readString(getCharset(body))
            return if (decode) RxHttpPlugins.onResultDecoder(result) else result
        }

        private fun formattingJson(json: String, indentSpaces: Int): String {
            if (indentSpaces >= 0) {
                try {
                    val tokener = JSONTokener(json)
                    if (json.startsWith("[")) {
                        val array = JSONArray(tokener)
                        if (tokener.more()) return json
                        return JSONStringer(indentSpaces).write(array).toString()
                    } else if (json.startsWith("{")) {
                        val obj = JSONObject(tokener)
                        if (tokener.more()) return json
                        return JSONStringer(indentSpaces).write(obj).toString()
                    }
                } catch (ignore: Throwable) {
                    return json
                }
            }
            return json
        }

        private fun isProbablyUtf8(buffer: Buffer): Boolean {
            try {
                val prefix = Buffer()
                buffer.copyTo(prefix, 0, minOf(64L, buffer.size))
                for (i in 0 until 16) {
                    if (prefix.exhausted()) break
                    val c = prefix.readUtf8CodePoint()
                    if (Character.isISOControl(c) && !Character.isWhitespace(c)) return false
                }
                return true
            } catch (e: EOFException) {
                return false
            }
        }

        private fun getCharset(body: RequestBody) = body.contentType()?.charset(Charsets.UTF_8) ?: Charsets.UTF_8
        private fun getCharset(body: ResponseBody) = body.contentType()?.charset(Charsets.UTF_8) ?: Charsets.UTF_8

        private fun hostHeader(url: HttpUrl): String {
            val host = if (url.host.contains(":")) "[" + url.host + "]" else url.host
            return host + ":" + url.port
        }

        private fun cookieHeader(cookies: List<Cookie>) = cookies.joinToString("; ") { it.name + "=" + it.value }

        private fun bodyHasUnknownEncoding(headers: Headers): Boolean {
            val encoding = headers["Content-Encoding"] ?: return false
            return !encoding.equals("identity", true) && !encoding.equals("gzip", true)
        }

        private fun printBody(responseBody: ResponseBody): Boolean {
            val mediaType = responseBody.contentType() ?: return false
            val type = mediaType.type
            val subtype = mediaType.subtype
            if (type.equals("text", true) || subtype.equals("json", true) || subtype.equals("xml", true)) return true
            if (type.equals("image", true) || type.equals("audio", true) ||
                type.equals("video", true) || subtype.equals("zip", true)) return false
            return mediaType.charset() != null && responseBody.contentLength() < 1024 * 1024
        }

        private fun readHeaders(headers: Headers): String = buildString {
            for (i in 0 until headers.size) append(headers.name(i)).append(": ").append(headers.value(i)).append("\n")
        }

        private fun promisesBody(response: Response) = OkHttpCompat.promisesBodyForLog(response)
    }
}
