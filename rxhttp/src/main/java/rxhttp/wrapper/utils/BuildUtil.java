package rxhttp.wrapper.utils;

import android.content.ContentResolver;
import android.content.Context;
import android.net.Uri;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.net.URLConnection;
import java.util.List;
import java.util.regex.Pattern;

import okhttp3.FormBody;
import okhttp3.Headers;
import okhttp3.HttpUrl;
import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.MultipartBody.Part;
import okhttp3.Request;
import okhttp3.RequestBody;
import rxhttp.wrapper.entity.KeyValuePair;
import rxhttp.wrapper.param.IRequest;

/**
 * User: ljx
 * Date: 2017/12/1
 * Time: 18:36
 */
public class BuildUtil {

    private static final Pattern PATH_TRAVERSAL = Pattern.compile("(.*/)?(\\.|%2e|%2E){1,2}(/.*)?");

    // Build Request
    public static Request buildRequest(@NotNull IRequest r, @NotNull Request.Builder builder) {
        builder.url(r.getHttpUrl())
            .method(r.getMethod().name(), r.buildRequestBody());
        Headers headers = r.getHeaders();
        // 仅在已设置请求头时覆盖默认值。
        if (headers != null) {
            builder.headers(headers);
        }
        return builder.build();
    }

    // Build FormBody
    public static RequestBody buildFormBody(List<KeyValuePair> pairs) {
        FormBody.Builder builder = new FormBody.Builder();
        // 有参数时依序写入。
        if (pairs != null) {
            for (KeyValuePair pair : pairs) {
                Object value = pair.getValue();
                // 普通表单和分段表单都跳过空值字段。
                if (value == null) continue;
                String name = pair.getKey();
                // 已编码的参数不能再次转义。
                if (pair.isEncoded()) {
                    builder.addEncoded(name, value.toString());
                } else {
                    builder.add(name, value.toString());
                }
            }
        }
        return builder.build();
    }

    // Build MultipartBody
    public static RequestBody buildMultipartBody(MediaType multiType, List<KeyValuePair> pairs, List<Part> partList) {
        MultipartBody.Builder builder = new MultipartBody.Builder();
        builder.setType(multiType);
        // 有参数时依序写入。
        if (pairs != null) {
            for (KeyValuePair pair : pairs) {
                Object value = pair.getValue();
                // 普通表单和分段表单都跳过空值字段。
                if (value == null) continue;
                String name = pair.getKey();
                builder.addFormDataPart(name, value.toString());
            }
        }
        // 有分段时逐项追加。
        if (partList != null) {
            for (Part part : partList) {
                builder.addPart(part);
            }
        }
        return builder.build();
    }

    //Build HttpUrl
    public static HttpUrl getHttpUrl(@NotNull String url, @Nullable List<KeyValuePair> queryList,
                                     @Nullable List<KeyValuePair> paths) {
        // 有路径变量时执行替换。
        if (paths != null) {
            for (KeyValuePair path : paths) {
                String name = path.getKey();
                Object value = path.getValue();
                // 路径占位符必须有实际值，避免留下未替换的路径段。
                if (value == null) {
                    throw new IllegalArgumentException("Path parameter \"" + name + "\" value must not be null.");
                }
                String replacement = PathEncoderKt.canonicalizeForPath(value.toString(), path.isEncoded());
                String newUrl = url.replace("{" + name + "}", replacement);
                // 拒绝替换后产生的目录穿越路径。
                if (PATH_TRAVERSAL.matcher(newUrl).matches()) {
                    throw new IllegalArgumentException(
                        "Path parameters shouldn't perform path traversal ('.' or '..'): " + name + " is " + value);
                }
                url = newUrl;
            }
        }
        HttpUrl httpUrl = HttpUrl.get(url);
        // 无查询参数时保留原地址。
        if (queryList == null || queryList.size() == 0) return httpUrl;
        HttpUrl.Builder builder = httpUrl.newBuilder();
        for (KeyValuePair pair : queryList) {
            String name = pair.getKey();
            Object object = pair.getValue();
            // 空对象无需转换。
            String value = object == null ? null : object.toString();
            // 已编码的参数不能再次转义。
            if (pair.isEncoded()) {
                builder.addEncodedQueryParameter(name, value);
            } else {
                builder.addQueryParameter(name, value);
            }
        }
        return builder.build();
    }

    //For compatibility with okHTTP 3.x version, only written in Java
    public static MediaType getMediaType(@Nullable String filename) {
        // 缺少文件名时无法推断类型。
        if (filename == null) return null;
        int index = filename.lastIndexOf(".") + 1;
        String fileSuffix = filename.substring(index);
        String contentType = URLConnection.guessContentTypeFromName(fileSuffix);
        // 仅在能识别 MIME 类型时构造媒体类型。
        return contentType != null ? MediaType.parse(contentType) : null;
    }

    //For compatibility with okHTTP 3.x version, only written in Java
    public static MediaType getMediaTypeByUri(Context context, Uri uri) {
        // 文件地址可直接读取本地路径。
        if (uri.getScheme().equals(ContentResolver.SCHEME_FILE)) {
            return BuildUtil.getMediaType((uri.getLastPathSegment()));
        } else {
            String contentType = context.getContentResolver().getType(uri);
            // 仅在能识别 MIME 类型时构造媒体类型。
            return contentType != null ? MediaType.parse(contentType) : null;
        }
    }
}
