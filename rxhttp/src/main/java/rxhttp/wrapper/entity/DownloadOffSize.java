package rxhttp.wrapper.entity;

/**
 * User: ljx
 * Date: 2022/9/27
 * Time: 17:13
 */
public class DownloadOffSize {

    public final long offSize;

    // 保存续传起点。
    public DownloadOffSize(long offSize) {
        this.offSize = offSize;
    }
}
