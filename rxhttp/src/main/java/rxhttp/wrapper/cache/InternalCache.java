package rxhttp.wrapper.cache;

import org.jetbrains.annotations.Nullable;

import java.io.IOException;

import okhttp3.Request;
import okhttp3.Response;

/**
 * RxHttp's internal cache interface. Applications shouldn't implement this: instead use {@link CacheManager}.
 */
public interface InternalCache {
    // 按请求与缓存键查询响应。
    @Nullable
    Response get(Request request, String key) throws IOException;

    // 保存缓存条目。
    Response put(Response response, String key) throws IOException;

    // 删除匹配的缓存记录。
    void remove(String key) throws IOException;

    // 清除全部缓存记录。
    void removeAll() throws IOException;

    // 返回当前缓存大小。
    long size() throws IOException;
}
