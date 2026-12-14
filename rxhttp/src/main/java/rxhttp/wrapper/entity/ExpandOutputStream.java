package rxhttp.wrapper.entity;

import android.content.Context;
import android.net.Uri;

import org.jetbrains.annotations.NotNull;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;

/**
 * User: ljx
 * Date: 2022/9/27
 * Time: 17:16
 */
public final class ExpandOutputStream<T> extends OutputStream {

    private final T expand;
    private final OutputStream os;

    // 将输出流与下载完成后的结果关联。
    public ExpandOutputStream(T expand, OutputStream os) {
        this.expand = expand;
        this.os = os;
    }

    // 打开实际写入流。
    public static ExpandOutputStream<String> open(File file, boolean append) throws FileNotFoundException {
        return new ExpandOutputStream<>(file.getAbsolutePath(), new FileOutputStream(file, append));
    }

    // 打开实际写入流。
    public static ExpandOutputStream<Uri> open(Context context, Uri uri, boolean append) throws FileNotFoundException {
        // 追加写入时保留已有内容。
        OutputStream os = context.getContentResolver().openOutputStream(uri, append ? "wa" : "w");
        return new ExpandOutputStream<>(uri, os);
    }

    // 取得下载对应的结果对象。
    public T getExpand() {
        return expand;
    }

    // 写入数据并维护传输状态。
    @Override
    public void write(int b) throws IOException {
        os.write(b);
    }

    // 写入数据并维护传输状态。
    @Override
    public void write(@NotNull byte[] b) throws IOException {
        os.write(b);
    }

    // 写入数据并维护传输状态。
    @Override
    public void write(@NotNull byte[] b, int off, int len) throws IOException {
        os.write(b, off, len);
    }

    // 关闭当前资源及其关联流。
    @Override
    public void close() throws IOException {
        os.close();
    }

    // 将缓冲数据刷新到磁盘。
    @Override
    public void flush() throws IOException {
        os.flush();
    }
}
