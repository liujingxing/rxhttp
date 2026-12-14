package rxhttp.wrapper.progress;

import org.jetbrains.annotations.NotNull;

import java.io.IOException;

import okhttp3.MediaType;
import okhttp3.RequestBody;
import okio.Buffer;
import okio.BufferedSink;
import okio.ForwardingSink;
import okio.Okio;
import okio.Sink;
import rxhttp.wrapper.callback.ProgressCallbackHelper;

//Track upload progress
public class ProgressRequestBody extends RequestBody {

    @NotNull
    private final RequestBody requestBody;
    @NotNull
    private final ProgressCallbackHelper callback;

    // 为原始正文绑定上传进度监听器。
    public ProgressRequestBody(@NotNull RequestBody requestBody, @NotNull ProgressCallbackHelper callback) {
        this.requestBody = requestBody;
        this.callback = callback;
    }

    // 获取待发送的请求体。
    @NotNull
    public RequestBody getRequestBody() {
        return requestBody;
    }

    // 返回正文的媒体类型。
    @Override
    public MediaType contentType() {
        return requestBody.contentType();
    }

    // 返回正文的字节长度。
    @Override
    public long contentLength() throws IOException {
        return requestBody.contentLength();
    }

    // 仅为真正的上传流添加字节计数，预读不触发进度。
    @Override
    public void writeTo(@NotNull BufferedSink sink) throws IOException {
        // 忽略缓冲和分析工具的预写以免重复计数。
        if (sink instanceof Buffer
            || sink.toString().contains(
            "com.android.tools.profiler.support.network.HttpTracker$OutputStreamTracker")) {
            requestBody.writeTo(sink);
        } else {
            BufferedSink bufferedSink = Okio.buffer(sink(sink));
            requestBody.writeTo(bufferedSink);
            bufferedSink.close();
        }
    }

    // 包装写入端以统计上传字节。
    private Sink sink(Sink sink) {
        callback.onStart(0);
        return new ForwardingSink(sink) {
            long contentLength = Long.MIN_VALUE;

            // 写入数据并维护传输状态。
            @Override
            public void write(@NotNull Buffer source, long byteCount) throws IOException {
                super.write(source, byteCount);
                // 首次查询时才计算正文大小。
                if (contentLength == Long.MIN_VALUE) {
                    contentLength = contentLength();
                }
                callback.onProgress(byteCount, contentLength);
            }
        };
    }
}
