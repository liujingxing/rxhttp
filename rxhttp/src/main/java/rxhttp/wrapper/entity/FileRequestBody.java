package rxhttp.wrapper.entity;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;

import okhttp3.MediaType;
import okhttp3.RequestBody;
import okio.BufferedSink;
import okio.Okio;
import okio.Source;
import rxhttp.wrapper.OkHttpCompat;

/**
 * For compatibility with okHTTP 3.x version, only written in Java
 * User: ljx
 * Date: 2021/6/24
 * Time: 21:13
 */
public class FileRequestBody extends RequestBody {

    private final File file;
    private final long skipSize;
    private final MediaType mediaType;

    // 校验文件及上传起点。
    public FileRequestBody(File file, long skipSize, @Nullable MediaType mediaType) {
        this.file = file;
        // 续传偏移不能为负。
        if (skipSize < 0) {
            throw new IllegalArgumentException("skipSize >= 0 required but it was " + skipSize);
        }
        // 跳过的字节数不能超过文件长度。
        if (skipSize > file.length()) {
            throw new IllegalArgumentException("skipSize cannot be larger than the file length. " +
                "The file length is " + file.length() + ", but it was " + skipSize);
        }
        this.skipSize = skipSize;
        this.mediaType = mediaType;
    }

    // 返回正文的媒体类型。
    @Override
    public MediaType contentType() {
        return mediaType;
    }

    // 返回正文的字节长度。
    @Override
    public long contentLength() throws IOException {
        return file.length() - skipSize;
    }

    // 将内容写入目标输出。
    @Override
    public void writeTo(@NotNull BufferedSink sink) throws IOException {
        InputStream input = null;
        Source source = null;
        try {
            input = new FileInputStream(file);
            // 仅续传时移动流位置。
            if (skipSize > 0) {
                long skip = input.skip(skipSize);
                // 未到达指定偏移时停止上传。
                if (skip != skipSize) {
                    throw new IllegalArgumentException(
                        "Expected to skip " + skipSize + " bytes, actually skipped " + skip + " bytes");
                }
            }
            source = Okio.source(input);
            sink.writeAll(source);
        } finally {
            OkHttpCompat.closeQuietly(source, input);
        }
    }
}
