package rxhttp.wrapper;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.Closeable;
import java.io.File;
import java.io.IOException;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;

import okhttp3.CookieJar;
import okhttp3.Headers;
import okhttp3.HttpUrl;
import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okhttp3.ResponseBody;
import okhttp3.internal.cache.DiskLruCache;
import okhttp3.internal.cache.DiskLruCache.Companion;
import okhttp3.internal.concurrent.TaskRunner;
import okhttp3.internal.http.StatusLine;
import okio.Buffer;
import okio.ByteString;
import okio.FileSystem;
import okio.Path;
import rxhttp.wrapper.exception.HttpStatusCodeException;
import rxhttp.wrapper.param.Param;
import rxhttp.wrapper.utils.Utils;

/**
 * 此类的作用在于兼用OkHttp版本  注意: 本类一定要用Java语言编写，kotlin将无法兼容新老版本
 * User: ljx
 * Date: 2020/5/17
 * Time: 15:28
 */
public class OkHttpCompat {

    private static String OKHTTP_USER_AGENT;

    // 判断响应是否需要解码。
    public static boolean needDecodeResult(Response response) {
        return !"false".equals(response.request().header(Param.DATA_DECRYPT));
    }

    // 关闭资源并忽略可恢复的关闭异常。
    public static void closeQuietly(Closeable... closeables) {
        // 空资源列表无需释放。
        if (closeables == null) return;
        for (Closeable closeable : closeables) {
            // 忽略未创建的资源。
            if (closeable == null) continue;
            Utils.closeQuietly(closeable);
        }
    }

    // 复制全部正文，供原始响应流关闭后读取。
    public static ResponseBody buffer(final ResponseBody body) throws IOException {
        Buffer buffer = new Buffer();
        body.source().readAll(buffer);
        return ResponseBody.create(body.contentType(), body.contentLength(), buffer);
    }

    // 将内容包装为OkHttp请求体。
    public static RequestBody create(@Nullable MediaType contentType, String content) {
        return RequestBody.create(contentType, content);
    }

    // 将内容包装为OkHttp请求体。
    public static RequestBody create(final @Nullable MediaType contentType, final ByteString content) {
        return RequestBody.create(contentType, content);
    }

    // 将内容包装为OkHttp请求体。
    public static RequestBody create(final @Nullable MediaType contentType, final byte[] content,
                                     final int offset, final int byteCount) {
        return RequestBody.create(contentType, content, offset, byteCount);
    }

    // 把请求体包装成 multipart 分段。
    public static MultipartBody.Part part(RequestBody body) {
        return MultipartBody.Part.create(body);
    }

    // 把请求体包装成 multipart 分段。
    public static MultipartBody.Part part(@Nullable Headers headers, RequestBody body) {
        return MultipartBody.Part.create(headers, body);
    }

    // 把请求体包装成 multipart 分段。
    public static MultipartBody.Part part(String name, @Nullable String filename, RequestBody body) {
        return MultipartBody.Part.createFormData(name, filename, body);
    }

    // 取得响应对应的请求。
    public static Request request(Response response) {
        return response.request();
    }

    // 读取地址中的路径段。
    public static List<String> pathSegments(Response response) {
        return response.request().url().pathSegments();
    }

    // 取得请求地址。
    public static HttpUrl url(Request request) {
        return request.url();
    }

    // 读取客户端的Cookie管理器。
    public static CookieJar cookieJar(OkHttpClient okHttpClient) {
        return okHttpClient.cookieJar();
    }

    // 查询指定请求头或响应头。
    public static String header(Response response, String name) {
        return response.header(name);
    }

    // 判断响应是否仅包含部分内容。
    public static boolean isPartialContent(Response response) {
        return response.code() == 206;
    }

    // 获取接收响应的时间戳。
    public static long receivedResponseAtMillis(Response response) {
        return response.receivedResponseAtMillis();
    }

    // 校验HTTP状态并返回成功正文。
    @NotNull
    public static ResponseBody throwIfFail(Response response) throws IOException {
        ResponseBody rawBody = response.body();
        // 非成功响应转为HTTP异常。
        if (!response.isSuccessful()) {
            try {
                ResponseBody bufferBody = buffer(rawBody);
                response = response.newBuilder().body(bufferBody).build();
                throw new HttpStatusCodeException(response);
            } finally {
                rawBody.close();
            }
        }
        return rawBody;
    }

    //从响应头 Content-Range 中，取 contentLength
    public static long getContentLength(Response response) {
        long contentLength = -1;
        ResponseBody body = response.body();
        // 存在正文时才读取内容。
        if (body != null) {
            // 正文长度已知时无需解析响应头。
            if ((contentLength = body.contentLength()) != -1) {
                return contentLength;
            }
        }
        String headerValue = response.header("Content-Range");
        // 有对应响应头时尝试解析备用长度。
        if (headerValue != null) {
            //响应头Content-Range格式 : bytes 100001-20000000/20000001
            try {
                int divideIndex = headerValue.indexOf("/"); //斜杠下标
                int blankIndex = headerValue.indexOf(" ");
                String fromToValue = headerValue.substring(blankIndex + 1, divideIndex);
                String[] split = fromToValue.split("-");
                long start = Long.parseLong(split[0]); //开始下载位置
                long end = Long.parseLong(split[1]);   //结束下载位置
                contentLength = end - start + 1;       //要下载的总长度
            } catch (Exception ignore) {
            }
        }
        return contentLength;
    }

    //解析http状态行
    public static StatusLine parse(String statusLine) throws IOException {
        // 适配OkHttp4的接口变更。
        if (okHttpVersionCompare("4.0.0") >= 0) {
            return StatusLine.Companion.parse(statusLine);
        } else {
            Class<StatusLine> statusLineClass = StatusLine.class;
            try {
                Method parse = statusLineClass.getDeclaredMethod("parse", String.class);
                return (StatusLine) parse.invoke(statusLineClass, statusLine);
            } catch (Exception e) {
                throw new IOException(e.getMessage());
            }
        }
    }

    // 按OkHttp版本创建磁盘缓存。
    public static DiskLruCache newDiskLruCache(File directory, int appVersion, int valueCount, long maxSize) {
        // 适配OkHttp5的接口变更。
        if (okHttpVersionCompare("5.0.0") >= 0) {
            return new DiskLruCache(FileSystem.SYSTEM, Path.get(directory), appVersion, valueCount, maxSize, TaskRunner.INSTANCE);
        } else {
            Class<?> fileSystemClass;
            Object fileSystem;
            try {
                fileSystemClass = Class.forName("okhttp3.internal.io.FileSystem");
                fileSystem = fileSystemClass.getDeclaredField("SYSTEM").get(null);
            } catch (Throwable e) {
                throw new RuntimeException(e);
            }
            // 适配OkHttp4.3起的接口。
            if (okHttpVersionCompare("4.3.0") >= 0) {
                try {
                    Constructor<DiskLruCache> constructor = DiskLruCache.class.getConstructor(fileSystemClass, File.class, int.class, int.class, long.class, TaskRunner.class);
                    return constructor.newInstance(fileSystem, directory, appVersion, valueCount, maxSize, TaskRunner.INSTANCE);
                } catch (Throwable ignore) {
                }
            // 适配OkHttp4的接口变更。
            } else if (okHttpVersionCompare("4.0.0") >= 0) {
                Companion companion = DiskLruCache.Companion;
                Class<? extends Companion> clazz = companion.getClass();
                try {
                    Method create = clazz.getDeclaredMethod("create", fileSystemClass, File.class, int.class, int.class, long.class);
                    return (DiskLruCache) create.invoke(companion, fileSystem, directory, appVersion, valueCount, maxSize);
                } catch (Throwable ignore) {
                }
            } else {
                Class<DiskLruCache> clazz = DiskLruCache.class;
                try {
                    Method create = clazz.getDeclaredMethod("create", fileSystemClass, File.class, int.class, int.class, long.class);
                    return (DiskLruCache) create.invoke(null, fileSystem, directory, appVersion, valueCount, maxSize);
                } catch (Throwable ignore) {
                }
            }
        }
        throw new RuntimeException("Please upgrade OkHttp to V3.12.0 or higher");
    }

    //okhttp版本比较，当前版本大于version2，返回 >0; 等于，返回=0; 否则，返回 <0
    public static int okHttpVersionCompare(String version2) {
        String[] okHttpUserAgentArr = getOkHttpUserAgent().split("/");
        String okhttpVersion = okHttpUserAgentArr[okHttpUserAgentArr.length - 1];
        return versionCompare(okhttpVersion, version2);
    }

    //获取OkHttp版本号
    public static String getOkHttpUserAgent() {
        // 复用已解析的客户端版本。
        if (OKHTTP_USER_AGENT != null) return OKHTTP_USER_AGENT;
        try {
            //5.0.0及以上版本获取userAgent方式
            Class<?> clazz = Class.forName("okhttp3.internal._UtilCommonKt");
            return OKHTTP_USER_AGENT = (String) clazz.getDeclaredField("USER_AGENT").get(null);
        } catch (Throwable ignore) {
        }

        try {
            //4.7.x及以上版本获取userAgent方式
            Class<?> clazz = Class.forName("okhttp3.internal.Util");
            return OKHTTP_USER_AGENT = (String) clazz.getDeclaredField("userAgent").get(null);
        } catch (Throwable ignore) {
        }
        try {
            Class<?> clazz = Class.forName("okhttp3.internal.Version");
            try {
                //4.x.x及以上版本获取userAgent方式
                Field userAgent = clazz.getDeclaredField("userAgent");
                return OKHTTP_USER_AGENT = (String) userAgent.get(null);
            } catch (Exception ignore) {
            }
            //4.x.x以下版本获取userAgent方式
            Method userAgent = clazz.getDeclaredMethod("userAgent");
            return OKHTTP_USER_AGENT = (String) userAgent.invoke(null);
        } catch (Throwable ignore) {
        }
        return OKHTTP_USER_AGENT = "okhttp/x.x.x";
    }

    // 先比较版本段的长度，再比较等长段的文本。
    private static int versionCompare(String version1, String version2) {
        String[] versionArr1 = version1.split("\\.");
        String[] versionArr2 = version2.split("\\.");
        int minLen = Math.min(versionArr1.length, versionArr2.length);
        int diff = 0;
        for (int i = 0; i < minLen; i++) {
            String v1 = versionArr1[i];
            String v2 = versionArr2[i];
            diff = v1.length() - v2.length();
            // 段长度相同时按文本比较数值。
            if (diff == 0) {
                diff = v1.compareTo(v2);
            }
            // 首个不同的版本段决定顺序。
            if (diff != 0) {
                break;
            }
        }
        // 首个不同的版本段决定比较结果。
        diff = (diff != 0) ? diff : (versionArr1.length - versionArr2.length);
        return diff;
    }

    @SuppressWarnings("deprecation")
    public static boolean promisesBodyForLog(okhttp3.Response response) {
        return okHttpVersionCompare("4.0.0") >= 0
            ? okhttp3.internal.http.HttpHeaders.promisesBody(response)
            : okhttp3.internal.http.HttpHeaders.hasBody(response);
    }
}
