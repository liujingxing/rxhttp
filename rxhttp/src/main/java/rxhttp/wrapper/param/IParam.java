package rxhttp.wrapper.param;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.Map.Entry;

import okhttp3.CacheControl;

/**
 * User: ljx
 * Date: 2019/1/19
 * Time: 10:25
 */
@SuppressWarnings("unchecked")
public interface IParam<P extends Param<P>> {

    // 设置请求地址。
    P setUrl(@NotNull String url);

    // 追加当前请求格式支持的参数。
    P add(String key, Object value);

    // 添加需要转义的路径变量。
    P addPath(String name, Object value);

    // 添加已编码的路径变量。
    P addEncodedPath(String name, Object value);

    // 批量追加请求参数。
    default P addAll(@NotNull Map<String, ?> map) {
        for (Entry<String, ?> entry : map.entrySet()) {
            add(entry.getKey(), entry.getValue());
        }
        return (P) this;
    }

    // 追加普通查询参数。
    P addQuery(String key, @Nullable Object value);

    // 追加已编码的查询参数。
    P addEncodedQuery(String key, @Nullable Object value);

    // 清除匹配的查询参数。
    P removeAllQuery(String key);

    // 覆盖同名查询参数。
    default P setQuery(String key, @Nullable Object value) {
        removeAllQuery(key);
        return addQuery(key, value);
    }

    // 使用已编码值覆盖同名查询参数。
    default P setEncodedQuery(String key, @Nullable Object value) {
        removeAllQuery(key);
        return addEncodedQuery(key, value);
    }

    // 批量追加普通查询参数。
    default P addAllQuery(String key, @Nullable List<?> values) {
        // 缺少批量参数时跳过处理。
        if (values == null) return addQuery(key, null);
        for (Object value : values) {
            addQuery(key, value);
        }
        return (P) this;
    }

    // 批量追加已编码的查询参数。
    default P addAllEncodedQuery(String key, @Nullable List<?> values) {
        // 缺少批量参数时跳过处理。
        if (values == null) return addEncodedQuery(key, null);
        for (Object value : values) {
            addEncodedQuery(key, value);
        }
        return (P) this;
    }

    // 批量追加普通查询参数。
    default P addAllQuery(@NotNull Map<String, ?> map) {
        for (Entry<String, ?> entry : map.entrySet()) {
            addQuery(entry.getKey(), entry.getValue());
        }
        return (P) this;
    }

    // 批量追加已编码的查询参数。
    default P addAllEncodedQuery(@NotNull Map<String, ?> map) {
        for (Entry<String, ?> entry : map.entrySet()) {
            addEncodedQuery(entry.getKey(), entry.getValue());
        }
        return (P) this;
    }

    /**
     * @return 判断是否对参数添加装饰，即是否添加公共参数
     */
    boolean isAssemblyEnabled();

    /**
     * 设置是否对参数添加装饰，即是否添加公共参数
     *
     * @param enabled true 是
     * @return Param
     */
    P setAssemblyEnabled(boolean enabled);

    // 设置或读取请求关联的标签。
    default P tag(@Nullable Object tag) {
        return tag(Object.class, tag);
    }

    // 设置或读取请求关联的标签。
    <T> P tag(Class<? super T> type, @Nullable T tag);

    // 配置HTTP缓存指令。
    P cacheControl(CacheControl cacheControl);
}
