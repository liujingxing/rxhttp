package rxhttp.wrapper.entity;

import android.content.ContentResolver;
import android.content.Context;
import android.net.Uri;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.io.InputStream;

import okhttp3.MediaType;
import okhttp3.RequestBody;
import okio.BufferedSink;
import okio.Okio;
import okio.Source;
import rxhttp.wrapper.OkHttpCompat;
import rxhttp.wrapper.utils.UriUtil;

/**
 * For compatibility with okHTTP 3.x version, only written in Java
 * User: ljx
 * Date: 2020/9/13
 * Time: 21:13
 */
public class UriRequestBody extends RequestBody {

    private final Uri uri;
    private final long skipSize;
    private final MediaType contentType;
    private final ContentResolver contentResolver;

    // 保存资源地址及上传偏移量。
    public UriRequestBody(Context context, Uri uri, long skipSize, @Nullable MediaType contentType) {
        this.uri = uri;
        // 续传偏移不能为负。
        if (skipSize < 0) {
            throw new IllegalArgumentException("skipSize >= 0 required but it was " + skipSize);
        }
        this.skipSize = skipSize;
        this.contentType = contentType;
        contentResolver = context.getContentResolver();
    }

    // 返回正文的媒体类型。
    @Override
    public MediaType contentType() {
        return contentType;
    }

    // 返回正文的字节长度。
    @Override
    public long contentLength() throws IOException {
        long fileLength = UriUtil.length(uri, contentResolver);
        // 续传起点不能超出文件范围。
        if (skipSize > 0 && skipSize > fileLength) {
            throw new IllegalArgumentException("skipSize cannot be larger than the file length. " +
                "The file length is " + fileLength + ", but it was " + skipSize);
        }
        return fileLength - skipSize;
    }

    // 将内容写入目标输出。
    @Override
    public void writeTo(@NotNull BufferedSink sink) throws IOException {
        InputStream input = null;
        Source source = null;
        try {
            input = contentResolver.openInputStream(uri);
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
