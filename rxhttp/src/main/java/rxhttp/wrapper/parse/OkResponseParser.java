package rxhttp.wrapper.parse;

import org.jetbrains.annotations.NotNull;

import java.io.IOException;

import okhttp3.Response;
import okhttp3.ResponseBody;
import rxhttp.wrapper.OkHttpCompat;
import rxhttp.wrapper.entity.EmptyResponseBody;
import rxhttp.wrapper.entity.OkResponse;

/**
 * User: ljx
 * Date: 2022/9/22
 * Time: 21:53
 */
public class OkResponseParser<T> implements Parser<OkResponse<T>> {

    public final Parser<T> parser;

    // 保留内部解析器以便同时返回响应元数据。
    public OkResponseParser(Parser<T> parser) {
        this.parser = parser;
    }

    // 将HTTP响应解析为目标类型。
    @Override
    public OkResponse<T> onParse(@NotNull Response response) throws IOException {
        ResponseBody rawBody = response.body();

        // Remove the body's source (the only stateful object) so we can pass the response along.
        Response emptyResponse =
            response
                .newBuilder()
                .body(new EmptyResponseBody(rawBody.contentType(), rawBody.contentLength()))
                .build();


        // 非成功状态保留错误正文。
        if (!emptyResponse.isSuccessful()) {
            try {
                // Buffer the entire body to avoid future I/O.
                ResponseBody bufferedBody = OkHttpCompat.buffer(rawBody);
                return OkResponse.error(bufferedBody, emptyResponse);
            } finally {
                rawBody.close();
            }
        }
        int code = emptyResponse.code();
        // 无内容响应不交给正文解析器。
        if (code == 204 || code == 205) {
            rawBody.close();
            return OkResponse.success(null, emptyResponse);
        }

        T body = parser.onParse(response);
        return OkResponse.success(body, emptyResponse);
    }
}
