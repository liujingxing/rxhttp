package rxhttp.wrapper.utils;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.json.JSONArray;
import org.json.JSONObject;
import org.json.JSONTokener;

import java.io.EOFException;
import java.io.IOException;
import java.nio.charset.Charset;
import java.util.List;

import kotlin.text.Charsets;
import okhttp3.Call;
import okhttp3.Cookie;
import okhttp3.CookieJar;
import okhttp3.Headers;
import okhttp3.HttpUrl;
import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.MultipartBody.Part;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okhttp3.ResponseBody;
import okhttp3.internal.http.HttpHeaders;
import okio.Buffer;
import okio.BufferedSource;
import rxhttp.Platform;
import rxhttp.RxHttpPlugins;
import rxhttp.internal.RxHttpVersion;
import rxhttp.wrapper.OkHttpCompat;
import rxhttp.wrapper.entity.FileRequestBody;
import rxhttp.wrapper.entity.UriRequestBody;
import rxhttp.wrapper.exception.ProxyException;
import rxhttp.wrapper.progress.ProgressRequestBody;

/**
 * User: ljx
 * Date: 2019/4/1
 * Time: 17:21
 */
public class LogUtil {

    private static final String TAG = "RxHttp";
    private static final String TAG_RXJAVA = "RxHttp-RxJava";

    private static boolean isDebug = false;
    //Segmenting logs If the log length is too long
    private static boolean isSegmentPrint = false;
    private static int indentSpaces = -1; //json数据缩进空间，默认不缩进

    /**
     * @param debug        Print a detailed request log if debug is true, Filter `RxHttp` keyword
     * @param segmentPrint Segment Print
     * @param indentSpaces Json data is formatted for output if indentSpaces > 0
     */
    public static void setDebug(boolean debug, boolean segmentPrint, int indentSpaces) {
        isDebug = debug;
        isSegmentPrint = segmentPrint;
        LogUtil.indentSpaces = indentSpaces;
    }

    // 判断调试日志是否启用。
    public static boolean isDebug() {
        return isDebug;
    }

    // 判断长日志是否分段输出。
    public static boolean isSegmentPrint() {
        return isSegmentPrint;
    }

    //Print RxJava Throwable
    public static void logRxJavaError(Throwable throwable) {
        // 关闭调试时跳过日志处理。
        if (!isDebug) return;
        String throwableName = throwable.getClass().getName();
        // 跳过 RxJava 已包装的未处理异常，避免重复打印。
        if (throwableName.equals("io.reactivex.rxjava3.exceptions.OnErrorNotImplementedException")
            || throwableName.equals("io.reactivex.exceptions.OnErrorNotImplementedException")) {
            return;
        }
        Platform.get().loge(TAG_RXJAVA, throwable);
    }

    //Print message and throwable
    public static void log(String message, Throwable throwable) {
        // 关闭调试时跳过日志处理。
        if (!isDebug) return;
        Platform.get().loge(TAG, message, throwable);
    }

    // 在调试模式下记录调用异常及请求地址。
    public static void logCall(@Nullable Call call, Throwable e) {
        // 关闭调试时跳过日志处理。
        if (!isDebug) return;
        // 有请求上下文时附上调用信息。
        Throwable throwable = call != null ? new ProxyException(call.request(), e) : e;
        Platform.get().loge(TAG, throwable);
    }

    // 按平台日志策略输出消息。
    public static void log(Throwable throwable) {
        // 关闭调试时跳过日志处理。
        if (!isDebug) return;
        Platform.get().loge(TAG, throwable);
    }


    // 按平台日志策略输出消息。
    public static void log(String msg) {
        // 关闭调试时跳过日志组装。
        if (!isDebug()) return;
        Platform.get().loge(TAG, msg);
    }

    //Print Request
    public static void log(@NotNull Request userRequest, CookieJar cookieJar) {
        // 关闭调试时跳过日志处理。
        if (!isDebug) return;
        try {
            Request.Builder requestBuilder = userRequest.newBuilder();
            StringBuilder builder = new StringBuilder("<------ ")
                .append(RxHttpVersion.userAgent).append(" ")
                .append(OkHttpCompat.getOkHttpUserAgent())
                .append(" request start ------>\n")
                .append(userRequest.method())
                .append(" ").append(userRequest.url());
            RequestBody body = userRequest.body();
            // 存在正文时才读取内容。
            if (body != null) {
                MediaType contentType = body.contentType();
                // 响应头存在时解析媒体类型。
                if (contentType != null) {
                    requestBuilder.header("Content-Type", contentType.toString());
                }
                long contentLength = body.contentLength();
                // 长度已知时可计算总体进度。
                if (contentLength != -1L) {
                    requestBuilder.header("Content-Length", String.valueOf(contentLength));
                    requestBuilder.removeHeader("Transfer-Encoding");
                } else {
                    requestBuilder.header("Transfer-Encoding", "chunked");
                    requestBuilder.removeHeader("Content-Length");
                }
            }

            // 补全默认主机头以贴近实际请求。
            if (userRequest.header("Host") == null) {
                requestBuilder.header("Host", hostHeader(userRequest.url()));
            }

            // 补全默认连接策略。
            if (userRequest.header("Connection") == null) {
                requestBuilder.header("Connection", "Keep-Alive");
            }

            // If we add an "Accept-Encoding: gzip" header field we're responsible for also decompressing
            // the transfer stream.
            // 范围请求或显式编码不使用默认压缩策略。
            if (userRequest.header("Accept-Encoding") == null
                && userRequest.header("Range") == null) {
                requestBuilder.header("Accept-Encoding", "gzip");
            }
            List<Cookie> cookies = cookieJar.loadForRequest(userRequest.url());
            // 有匹配的Cookie时才拼接请求头。
            if (!cookies.isEmpty()) {
                requestBuilder.header("Cookie", cookieHeader(cookies));
            }
            // 补全客户端默认标识。
            if (userRequest.header("User-Agent") == null) {
                requestBuilder.header("User-Agent", OkHttpCompat.getOkHttpUserAgent());
            }
            builder.append("\n").append(readHeaders(requestBuilder.build().headers()));
            // 存在正文时才读取内容。
            if (body != null) {
                builder.append("\n");
                // 未知编码的请求体不能直接按文本输出。
                if (bodyHasUnknownEncoding(userRequest.headers())) {
                    builder.append("(binary ")
                        .append(body.contentLength())
                        .append("-byte encoded body omitted)");
                } else {
                    builder.append(formattingJson(requestBody2Str(body), indentSpaces));
                }
            }
            Platform.get().logd(TAG, builder.toString());
        } catch (Throwable e) {
            Platform.get().loge(TAG, new ProxyException("Request start log printing failed", e));
        }
    }

    //Print Response
    public static void log(@NotNull Response response, @NotNull LogTime logTime) {
        // 关闭调试时跳过日志处理。
        if (!isDebug) return;
        try {
            ResponseBody responseBody = response.body();
            Request request = response.request();
            long requestCostMs = logTime.tookMs();
            long readBodyCostMs = 0;
            String result;
            // 无响应正文时只记录元数据。
            if (!promisesBody(response) || responseBody == null) {
                result = "No Response Body";
            // 未知编码的正文不按文本解读。
            } else if (bodyHasUnknownEncoding(response.headers())) {
                result = "(binary " + responseBody.contentLength() + "-byte encoded body omitted)";
            // 对不适合展示的正文省略内容。
            } else if (!printBody(responseBody)) {
                result = "(binary " + responseBody.contentLength() + "-byte non-text body omitted)";
            } else {
                result = formattingJson(response2Str(response), indentSpaces);
                readBodyCostMs = logTime.tookMs() - requestCostMs;
            }
            StringBuilder builder = new StringBuilder("<------ ")
                .append(RxHttpVersion.userAgent).append(" ")
                .append(OkHttpCompat.getOkHttpUserAgent())
                .append(" request end ------>\n")
                .append(request.method()).append(" ").append(request.url())
                .append("\n\n").append(response.protocol()).append(" ")
                .append(response.code()).append(" ").append(response.message())
                .append(" ").append(requestCostMs).append("ms")
                // 有读取耗时时再记录计时信息。
                .append(readBodyCostMs > 0 ? " " + readBodyCostMs + "ms" : "")
                .append("\n").append(readHeaders(response.headers()))
                .append("\n").append(result);
            Platform.get().logi(TAG, builder.toString());
        } catch (Throwable e) {
            Platform.get().loge(TAG, new ProxyException("Request end log printing failed", e));
        }
    }

    // 将可安全读取的请求体转为日志文本。
    private static String requestBody2Str(@NotNull RequestBody body) throws IOException {
        // 解开进度包装以判断原始正文类型。
        if (body instanceof ProgressRequestBody) {
            body = ((ProgressRequestBody) body).getRequestBody();
        }
        // 分段正文逐项格式化。
        if (body instanceof MultipartBody) {
            return multipartBody2Str((MultipartBody) body);
        }
        long contentLength = -1;
        try {
            contentLength = body.contentLength();
        } catch (IOException e) {
            e.printStackTrace();
        }
        // 文件内容只记录摘要。
        if (body instanceof FileRequestBody) {
            return "(binary " + contentLength + "-byte file body omitted)";
        // 资源流只记录摘要。
        } else if (body instanceof UriRequestBody) {
            return "(binary " + contentLength + "-byte uri body omitted)";
        // 双工请求不能为日志预读。
        } else if (versionGte3140() && body.isDuplex()) {
            return "(binary " + contentLength + "-byte duplex body omitted)";
        // 一次性正文不能重复消费。
        } else if (versionGte3140() && body.isOneShot()) {
            return "(binary " + contentLength + "-byte one-shot body omitted)";
        } else {
            Buffer buffer = new Buffer();
            body.writeTo(buffer);
            // 二进制内容不按文本解码。
            if (!isProbablyUtf8(buffer)) {
                return "(binary " + body.contentLength() + "-byte body omitted)";
            } else {
                return buffer.readString(getCharset(body));
            }
        }
    }

    // 逐段生成表单日志摘要。
    private static String multipartBody2Str(MultipartBody multipartBody) {
        final byte[] colonSpace = {':', ' '};
        final byte[] CRLF = {'\r', '\n'};
        final byte[] dashDash = {'-', '-'};
        Buffer sink = new Buffer();
        for (Part part : multipartBody.parts()) {
            Headers headers = part.headers();
            RequestBody body = part.body();
            sink.write(dashDash)
                .writeUtf8(multipartBody.boundary())
                .write(CRLF);
            // 仅在已设置请求头时覆盖默认值。
            if (headers != null) {
                for (int i = 0, size = headers.size(); i < size; i++) {
                    sink.writeUtf8(headers.name(i))
                        .write(colonSpace)
                        .writeUtf8(headers.value(i))
                        .write(CRLF);
                }
            }
            MediaType contentType = body.contentType();
            // 响应头存在时解析媒体类型。
            if (contentType != null) {
                sink.writeUtf8("Content-Type: ")
                    .writeUtf8(contentType.toString())
                    .write(CRLF);
            }
            long contentLength = -1;
            try {
                contentLength = body.contentLength();
            } catch (IOException e) {
                e.printStackTrace();
            }
            sink.writeUtf8("Content-Length: ")
                .writeDecimalLong(contentLength)
                .write(CRLF);

            // 分段正文逐项格式化。
            if (body instanceof MultipartBody) {
                sink.write(CRLF)
                    .writeUtf8(multipartBody2Str((MultipartBody) body));
            // 文件内容只记录摘要。
            } else if (body instanceof FileRequestBody) {
                sink.writeUtf8("(binary " + contentLength + "-byte file body omitted)");
            // 资源流只记录摘要。
            } else if (body instanceof UriRequestBody) {
                sink.writeUtf8("(binary " + contentLength + "-byte uri body omitted)");
            // 双工请求不能为日志预读。
            } else if (versionGte3140() && body.isDuplex()) {
                sink.writeUtf8("(binary " + contentLength + "-byte duplex body omitted)");
            // 一次性正文不能重复消费。
            } else if (versionGte3140() && body.isOneShot()) {
                sink.writeUtf8("(binary " + contentLength + "-byte one-shot body omitted)");
            // 超过 1 KiB 的分段仅记录长度，不读取内容。
            } else if (contentLength > 1024) {
                sink.writeUtf8("(binary " + contentLength + "-byte body omitted)");
            } else {
                try {
                    body.writeTo(sink);
                } catch (IOException e) {
                    e.printStackTrace();
                }
            }
            // 正文非空时再追加内容。
            if (contentLength > 0) sink.write(CRLF);
            sink.write(CRLF);
        }
        sink.write(dashDash)
            .writeUtf8(multipartBody.boundary())
            .write(dashDash);
        return sink.readString(getCharset(multipartBody));
    }

    // 判断客户端是否支持一次性和双工正文。
    private static boolean versionGte3140() {
        return OkHttpCompat.okHttpVersionCompare("3.14.0") >= 0;
    }

    // 判断是否可使用OkHttp4接口。
    private static boolean versionGte400() {
        return OkHttpCompat.okHttpVersionCompare("4.0.0") >= 0;
    }

    // 将响应元数据和可读正文组合为日志。
    @SuppressWarnings("deprecation")
    private static String response2Str(Response response) throws IOException {
        ResponseBody body = response.body();
        boolean onResultDecoder = OkHttpCompat.needDecodeResult(response);

        BufferedSource source = body.source();
        source.request(Long.MAX_VALUE); // Buffer the entire body.
        Buffer buffer = source.buffer();
        String result;
        // 仅将可读文本作为字符串展示。
        if (isProbablyUtf8(buffer)) {
            result = buffer.clone().readString(getCharset(body));
            // 根据请求配置解码结果。
            if (onResultDecoder) {
                result = RxHttpPlugins.onResultDecoder(result);
            }
        } else {
            result = "(binary " + buffer.size() + "-byte body omitted)";
        }
        return result;
    }

    //format json
    private static String formattingJson(String json, int indentSpaces) {
        // 启用缩进时格式化JSON。
        if (indentSpaces >= 0) {
            try {
                JSONTokener jsonTokener = new JSONTokener(json);
                // 按数组根节点格式化。
                if (json.startsWith("[")) {
                    JSONArray jsonObject = new JSONArray(jsonTokener);
                    // 有尾随内容时避免丢失原文。
                    if (jsonTokener.more()) {
                        //https://github.com/liujingxing/rxhttp/issues/463
                        return json;
                    }
                    return new JSONStringer(indentSpaces).write(jsonObject).toString();
                // 按对象根节点格式化。
                } else if (json.startsWith("{")) {
                    JSONObject jsonObject = new JSONObject(jsonTokener);
                    // 有尾随内容时避免丢失原文。
                    if (jsonTokener.more()) {
                        //https://github.com/liujingxing/rxhttp/issues/463
                        return json;
                    }
                    return new JSONStringer(indentSpaces).write(jsonObject).toString();
                }
            } catch (Throwable ignore) {
                return json;
            }
        }
        return json;
    }

    // 采样前缀判断内容是否可作为文本展示。
    private static boolean isProbablyUtf8(Buffer buffer) {
        try {
            Buffer prefix = new Buffer();
            // 短缓冲区只采样实际可读字节。
            long byteCount = buffer.size() < 64 ? buffer.size() : 64;
            buffer.copyTo(prefix, 0, byteCount);
            for (int i = 0; i < 16; i++) {
                // 样本读完后停止检查。
                if (prefix.exhausted()) {
                    break;
                }
                int codePoint = prefix.readUtf8CodePoint();
                // 非空白控制字符通常表示二进制内容。
                if (Character.isISOControl(codePoint) && !Character.isWhitespace(codePoint)) {
                    return false;
                }
            }
            return true;
        } catch (EOFException e) {
            return false; // Truncated UTF-8 sequence.
        }
    }

    // 从媒体类型推断正文字符集。
    private static Charset getCharset(RequestBody requestBody) {
        MediaType mediaType = requestBody.contentType();
        // 优先使用媒体类型声明的字符集。
        return mediaType != null ? mediaType.charset(Charsets.UTF_8) : Charsets.UTF_8;
    }

    // 从媒体类型推断正文字符集。
    private static Charset getCharset(ResponseBody responseBody) {
        MediaType mediaType = responseBody.contentType();
        // 优先使用媒体类型声明的字符集。
        return mediaType != null ? mediaType.charset(Charsets.UTF_8) : Charsets.UTF_8;
    }


    // 组合主机和端口生成请求头。
    private static String hostHeader(HttpUrl url) {
        // IPv6地址需要方括号。
        String host = url.host().contains(":")
            ? "[" + url.host() + "]"
            : url.host();
        return host + ":" + url.port();
    }

    /**
     * Returns a 'Cookie' HTTP request header with all cookies, like {@code a=b; c=d}.
     */
    private static String cookieHeader(List<Cookie> cookies) {
        StringBuilder cookieHeader = new StringBuilder();
        for (int i = 0, size = cookies.size(); i < size; i++) {
            // 后续条目之间添加分隔符。
            if (i > 0) {
                cookieHeader.append("; ");
            }
            Cookie cookie = cookies.get(i);
            cookieHeader.append(cookie.name()).append('=').append(cookie.value());
        }
        return cookieHeader.toString();
    }

    // 检查正文是否使用无法识别的编码。
    private static boolean bodyHasUnknownEncoding(Headers headers) {
        String contentEncoding = headers.get("Content-Encoding");
        return contentEncoding != null
            && !contentEncoding.equalsIgnoreCase("identity")
            && !contentEncoding.equalsIgnoreCase("gzip");
    }

    // 按媒体类型判断是否展示正文。
    private static boolean printBody(@NotNull ResponseBody responseBody) {
        MediaType mediaType = responseBody.contentType();
        // 优先使用媒体类型声明的字符集。
        if (mediaType != null) {
            String type = mediaType.type();
            String subtype = mediaType.subtype();

            // 文本及结构化数据允许打印。
            if (type.equalsIgnoreCase("text") || subtype.equalsIgnoreCase("json")
                || subtype.equalsIgnoreCase("xml"))
                return true;

            // 媒体文件和压缩包跳过正文打印。
            if (type.equalsIgnoreCase("image") || type.equalsIgnoreCase("audio")
                || type.equalsIgnoreCase("video") || subtype.equalsIgnoreCase("zip"))
                return false;
        }
        //Considering that the contentType may be misused, try to print if the contentLength is less than 1M
        return mediaType != null && mediaType.charset() != null && responseBody.contentLength() < 1024 * 1024;
    }

    /**
     * Since OkHttp v4.9.2, the {@link Headers#toString()} method, will hide sensitive information
     * in the Authorization, Cookie, proxy-authorization, and set-cookie headers, so they are read manually
     *
     * @param headers okhttp3.Headers
     * @return String
     */
    private static String readHeaders(Headers headers) {
        StringBuilder builder = new StringBuilder();
        int size = headers.size();
        for (int i = 0; i < size; i++) {
            builder.append(headers.name(i))
                .append(": ")
                .append(headers.value(i))
                .append("\n");
        }
        return builder.toString();
    }

    // 根据请求方法和响应状态判断是否有正文。
    @SuppressWarnings("deprecation")
    private static boolean promisesBody(Response response) {
        //The `HttpHeaders.hasBody` method was removed from okhttp 4.0.0, but was restored and deprecated in 4.0.1
        // 按OkHttp主版本选择兼容接口。
        return versionGte400() ? HttpHeaders.promisesBody(response) : HttpHeaders.hasBody(response);
    }
}
