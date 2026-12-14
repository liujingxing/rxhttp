package rxhttp.wrapper.entity;

import org.jetbrains.annotations.Nullable;

import okhttp3.MediaType;
import okhttp3.ResponseBody;
import okio.BufferedSource;

/**
 * User: ljx
 * Date: 2022/9/5
 * Time: 15:14
 */
public final class EmptyResponseBody extends ResponseBody {
    private final @Nullable MediaType contentType;
    private final long contentLength;

    // 为仅保留元数据的响应提供空正文。
    public EmptyResponseBody(@Nullable MediaType contentType, long contentLength) {
        this.contentType = contentType;
        this.contentLength = contentLength;
    }

    // 返回正文的媒体类型。
    @Override
    public MediaType contentType() {
        return contentType;
    }

    // 返回正文的字节长度。
    @Override
    public long contentLength() {
        return contentLength;
    }

    // 原始正文已经转换，禁止再次读取。
    @Override
    public BufferedSource source() {
        throw new IllegalStateException("Cannot read raw response body of a converted body.");
    }
}
