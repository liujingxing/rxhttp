package rxhttp.wrapper.entity;

import org.jetbrains.annotations.Nullable;

/**
 * User: ljx
 * Date: 2019/1/20
 * Time: 18:15
 */
public class Progress<T> {

    private final long currentSize;//当前已完成的字节大小
    private final long totalSize; //总字节大小
    private final long speed;  //网速, 1秒更新一次 单位: byte/s

    @Nullable
    private T result; //http返回结果,上传/下载完成时才有值

    // 记录传输统计或最终结果。
    public Progress(@Nullable T result) {
        this(0, 0, 0);
        this.result = result;
    }

    // 记录传输统计或最终结果。
    public Progress(long currentSize, long totalSize, long speed) {
        this.currentSize = currentSize;
        this.totalSize = totalSize;
        this.speed = speed;
    }

    // 获取传输完成后的业务结果。
    @Nullable
    public T getResult() {
        return result;
    }

    //返回上传/下载速度，单位: byte/s
    public long getSpeed() {
        return speed;
    }

    //根据当前速度计算，上传/下载剩余时间，单位: s (注：剩余时间是不精准的)
    public long calculateRemainingTime() {
        // 总长度未知时无法估算。
        if (totalSize == -1) return -1;
        long remainingSize = totalSize - currentSize;
        // 完成后无需等待。
        if (remainingSize == 0) return 0;
        // 零速度下无法估算耗时。
        if (speed == 0) return -1;
        long remainingTime = remainingSize / speed;
        // 不足一秒的余量向上取整。
        if (remainingSize % speed > 0) remainingTime++;
        return remainingTime;
    }

    //return [0, 100]
    public int getProgress() {
        return (int) (getFraction() * 100);
    }

    //return [0.0, 1.0]
    public float getFraction() {
        // 总长度未知时将比例显示为零。
        if (totalSize == -1) return 0.0f;
        // 排除未知标记以外的负长度。
        if (totalSize < 0) {
            throw new IllegalArgumentException("totalSize must be greater than 0, but it was " + totalSize);
        }
        // 已传输量不能超过总长度。
        if (currentSize > totalSize) {
            throw new IllegalArgumentException("totalSize can't be greater than totalSize, " + "currentSize=" + currentSize + " totalSize=" + totalSize);
        }
        return currentSize * 1.0f / totalSize;
    }

    // 读取已传输字节数。
    public long getCurrentSize() {
        return currentSize;
    }

    // 读取总字节数。
    public long getTotalSize() {
        return totalSize;
    }

    // 生成供诊断使用的文本表示。
    @Override
    public String toString() {
        return "Progress{" + "fraction=" + getFraction() + ", currentSize=" + currentSize + ", totalSize=" + totalSize + ", speed=" + speed + '}';
    }
}
