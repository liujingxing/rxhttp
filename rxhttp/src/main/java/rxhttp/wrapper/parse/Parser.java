package rxhttp.wrapper.parse;

import java.io.IOException;

import okhttp3.Response;

/**
 *[okhttp3.Response] to T
 * User: ljx
 * Date: 2018/10/23
 * Time: 13:49
 */
public interface Parser<T> {

    // 将HTTP响应解析为目标类型。
    T onParse(Response response) throws IOException;
}
