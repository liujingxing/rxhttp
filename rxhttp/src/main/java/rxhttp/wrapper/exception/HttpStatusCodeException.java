package rxhttp.wrapper.exception;

import java.io.IOException;

import okhttp3.Headers;
import okhttp3.HttpUrl;
import okhttp3.Protocol;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

/**
 * Http 状态码 code < 200 || code >= 300, 抛出此异常
 * <p>
 * 可通过{@link #getLocalizedMessage()}方法获取code
 * User: ljx
 * Date: 2019-06-09
 * Time: 09:56
 */
public final class HttpStatusCodeException extends IOException {

    private final Protocol protocol; //http协议
    private final int statusCode; //Http响应状态吗
    private final String requestMethod; //请求方法，Get/Post等
    private final HttpUrl httpUrl; //请求Url及查询参数
    private final Headers responseHeaders; //响应头
    private final ResponseBody body;
    private String result;    //返回结果

    // 保存失败响应的状态和请求信息。
    public HttpStatusCodeException(Response response) {
        super(response.message());
        protocol = response.protocol();
        statusCode = response.code();
        Request request = response.request();
        requestMethod = request.method();
        httpUrl = request.url();
        responseHeaders = response.headers();
        body = response.body();
    }

    // 生成面向调用方的错误消息。
    @Override
    public String getLocalizedMessage() {
        return String.valueOf(statusCode);
    }

    // 获取HTTP状态码。
    public int getStatusCode() {
        return statusCode;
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

    // 读取异常响应正文。
    public ResponseBody getResponseBody() {
        return body;
    }

    // 获取传输完成后的业务结果。
    public String getResult() throws IOException {
        // 禁止将空结果作为成功响应。
        if (result == null) {
            result = body.string();
        }
        return result;
    }

    // 生成供诊断使用的文本表示。
    @Override
    public String toString() {
        return getClass().getName() + ": " + protocol + " " + statusCode + " " + getMessage();
    }
}
