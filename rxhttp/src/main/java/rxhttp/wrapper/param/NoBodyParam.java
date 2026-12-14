package rxhttp.wrapper.param;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

import okhttp3.RequestBody;

/**
 * Get、Head没有body的请求调用此类
 * User: ljx
 * Date: 2019-09-09
 * Time: 21:08
 */
public class NoBodyParam extends AbstractParam<NoBodyParam> {

    /**
     * @param url    请求路径
     * @param method Method#GET  Method#HEAD  Method#DELETE
     */
    public NoBodyParam(String url, Method method) {
        super(url, method);
    }

    // 将无正文请求的参数追加到查询串。
    @Override
    public NoBodyParam add(String key, @Nullable Object value) {
        return addQuery(key, value);
    }

    // 追加已编码的查询参数。
    public NoBodyParam addEncoded(String key, @Nullable Object value) {
        return addEncodedQuery(key, value);
    }

    // 批量追加已编码的查询参数。
    public NoBodyParam addAllEncoded(@NotNull Map<String, ?> map) {
        return addAllEncodedQuery(map);
    }

    // 获取待发送的请求体。
    @Override
    public final RequestBody getRequestBody() {
        return null;
    }

    // 生成供诊断使用的文本表示。
    @Override
    public String toString() {
        String url = getSimpleUrl();
        // 只有绝对地址才能安全地构建带参数的日志地址。
        if (url.startsWith("http")) {
            url = getUrl();
        }
        return url;
    }
}
