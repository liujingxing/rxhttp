package rxhttp.wrapper.entity;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.File;

/**
 * User: ljx
 * Date: 2022/9/27
 * Time: 18:54
 */
public class UpFile {

    private final String key;
    private final File file;
    private final String filename;
    private final long skipSize;

    // 保存上传文件与表单信息。
    public UpFile(String key, String path) {
        this(key, new File(path));
    }

    // 保存上传文件与表单信息。
    public UpFile(String key, File file) {
        this(key, file, file.getName());
    }

    // 保存上传文件与表单信息。
    public UpFile(String key, File file, String filename) {
        this(key, file, filename, 0);
    }

    // 保存上传文件与表单信息。
    public UpFile(@NotNull String key, @NotNull File file, @Nullable String filename, long skipSize) {
        this.key = key;
        this.file = file;
        this.filename = filename;
        this.skipSize = skipSize;
    }

    // 获取参数名。
    public String getKey() {
        return key;
    }

    // 读取待上传文件。
    public File getFile() {
        return file;
    }

    // 返回提交给服务端的文件名。
    public String getFilename() {
        return filename;
    }

    // 获取上传前要跳过的字节数。
    public long getSkipSize() {
        return skipSize;
    }
}
