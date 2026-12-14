package rxhttp.wrapper.exception;


import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;

import okhttp3.Headers;
import okhttp3.HttpUrl;
import okhttp3.Request;
import okhttp3.Response;

/**
 * User: ljx
 * Date: 2018/10/23
 * Time: 22:29
 */
public class ParseException extends IOException {

    private final String errorCode;

    private final String requestMethod; //请求方法，Get/Post等
    private final HttpUrl httpUrl; //请求Url及查询参数
    private final Headers responseHeaders; //响应头

    // 保留业务错误信息及请求现场。
    public ParseException(@NotNull String code, String message, Response response) {
        super(message);
        errorCode = code;

        Request request = response.request();
        requestMethod = request.method();
        httpUrl = request.url();
        responseHeaders = response.headers();
    }

    // 读取业务错误码。
    public String getErrorCode() {
        return errorCode;
    }

    // 返回失败请求的HTTP方法。
    public String getRequestMethod() {
        return requestMethod;
    }

    // 返回发生异常的地址。
    public String getRequestUrl() {
        return httpUrl.toString();
    }

    // 获取触发异常的请求地址。
    public HttpUrl getHttpUrl() {
        return httpUrl;
    }

    // 读取异常响应头。
    public Headers getResponseHeaders() {
        return responseHeaders;
    }

    // 生成面向调用方的错误消息。
    @Nullable
    @Override
    public String getLocalizedMessage() {
        return errorCode;
    }

    // 生成供诊断使用的文本表示。
    @Override
    public String toString() {
        String result = getClass().getName() + ": code is " + errorCode;
        String message = getMessage();
        // 优先展示非空的异常信息。
        if (message != null && !message.trim().isEmpty()) {
            result += ", " + message;
        }
        return result;
    }
}
