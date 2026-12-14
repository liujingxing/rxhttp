package rxhttp.wrapper.utils;

import java.util.concurrent.TimeUnit;

/**
 * User: ljx
 * Date: 2019-11-30
 * Time: 18:37
 */
public class LogTime {

    private final long startNs;

    // 记录请求起始时间。
    public LogTime() {
        this.startNs = System.nanoTime();
    }

    // 返回经过的毫秒数。
    public long tookMs() {
        return TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNs);
    }
}
