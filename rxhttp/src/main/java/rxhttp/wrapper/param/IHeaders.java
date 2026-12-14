package rxhttp.wrapper.param;

import org.jetbrains.annotations.NotNull;

import java.util.Map;
import java.util.Map.Entry;

import okhttp3.Headers;
import okhttp3.Headers.Builder;

/**
 * User: ljx
 * Date: 2019/1/22
 * Time: 13:58
 */
@SuppressWarnings("unchecked")
public interface IHeaders<P extends Param<P>> {

    // 获取当前请求头快照。
    Headers getHeaders();

    // 获取可编辑的请求头构建器。
    Headers.Builder getHeadersBuilder();

    // 替换请求头构建器。
    P setHeadersBuilder(Headers.Builder builder);

    // 查询指定名称的请求头。
    default String getHeader(String key) {
        return getHeadersBuilder().get(key);
    }

    // 追加请求头并保留同名值。
    default P addHeader(String key, String value) {
        getHeadersBuilder().add(key, value);
        return (P) this;
    }

    // 允许追加包含非ASCII字符的请求头。
    default P addNonAsciiHeader(String key, String value) {
        getHeadersBuilder().addUnsafeNonAscii(key, value);
        return (P) this;
    }

    // 用非ASCII值替换同名请求头。
    default P setNonAsciiHeader(String key, String value) {
        Builder builder = getHeadersBuilder();
        builder.removeAll(key);
        builder.addUnsafeNonAscii(key, value);
        return (P) this;
    }

    // 追加请求头并保留同名值。
    default P addHeader(String line) {
        getHeadersBuilder().add(line);
        return (P) this;
    }

    // 批量追加请求头。
    default P addAllHeader(@NotNull Map<String, String> headers) {
        for (Entry<String, String> entry : headers.entrySet()) {
            addHeader(entry.getKey(), entry.getValue());
        }
        return (P) this;
    }

    // 批量追加请求头。
    default P addAllHeader(Headers headers) {
        getHeadersBuilder().addAll(headers);
        return (P) this;
    }

    // 覆盖同名请求头。
    default P setHeader(String key, String value) {
        getHeadersBuilder().set(key, value);
        return (P) this;
    }

    // 批量设置请求头。
    default P setAllHeader(@NotNull Map<String, String> headers) {
        for (Entry<String, String> entry : headers.entrySet()) {
            setHeader(entry.getKey(), entry.getValue());
        }
        return (P) this;
    }

    // 清除匹配的请求头。
    default P removeAllHeader(String key) {
        getHeadersBuilder().removeAll(key);
        return (P) this;
    }

    /**
     * 设置断点下载开始位置，结束位置默认为文件末尾
     *
     * @param startIndex 开始位置
     * @return Param
     */
    default P setRangeHeader(long startIndex) {
        return setRangeHeader(startIndex, -1);
    }

    /**
     * 设置断点下载范围
     * 注：
     * 1、开始位置小于0，及代表下载完整文件
     * 2、结束位置要大于开始位置，否则结束位置默认为文件末尾
     *
     * @param startIndex 开始位置
     * @param endIndex   结束位置
     * @return Param
     */
    default P setRangeHeader(long startIndex, long endIndex) {
        // 终点早于起点时省略上限，读取到资源末尾。
        if (endIndex < startIndex) endIndex = -1;
        String headerValue = "bytes=" + startIndex + "-";
        // 仅在指定终点时写入范围上限。
        if (endIndex >= 0) {
            headerValue = headerValue + endIndex;
        }
        return addHeader("Range", headerValue);
    }
}
