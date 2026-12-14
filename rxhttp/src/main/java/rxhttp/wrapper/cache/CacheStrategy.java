package rxhttp.wrapper.cache;

/**
 * 缓存策略
 * User: ljx
 * Date: 2019-12-15
 * Time: 20:58
 */
public class CacheStrategy {

    private String cacheKey; //缓存读写时的key
    private long cacheValidTime = Long.MAX_VALUE; //缓存有效时间  默认Long.MAX_VALUE，代表永久有效
    private CacheMode cacheMode; //缓存模式

    // 保存缓存键、有效期和读写模式。
    public CacheStrategy(CacheStrategy cacheStrategy) {
        this.cacheKey = cacheStrategy.cacheKey;
        this.cacheMode = cacheStrategy.cacheMode;
        setCacheValidTime(cacheStrategy.cacheValidTime);
    }

    // 保存缓存键、有效期和读写模式。
    public CacheStrategy(CacheMode cacheMode) {
        this.cacheMode = cacheMode;
    }

    // 保存缓存键、有效期和读写模式。
    public CacheStrategy(CacheMode cacheMode, long cacheValidTime) {
        this.cacheMode = cacheMode;
        setCacheValidTime(cacheValidTime);
    }

    // 获取当前请求的缓存键。
    public String getCacheKey() {
        return cacheKey;
    }

    // 指定当前请求的缓存键。
    public void setCacheKey(String key) {
        this.cacheKey = key;
    }

    // 读取缓存有效时长。
    public long getCacheValidTime() {
        return cacheValidTime;
    }

    // 设置缓存有效时长。
    public void setCacheValidTime(long validTime) {
        // 拒绝非正的缓存有效期。
        if (validTime <= 0) {
            throw new IllegalArgumentException("validTime > 0 required but it was " + validTime);
        }
        this.cacheValidTime = validTime;
    }

    // 获取缓存读写模式。
    public CacheMode getCacheMode() {
        return cacheMode;
    }

    // 设置缓存读写模式。
    public void setCacheMode(CacheMode cacheMode) {
        this.cacheMode = cacheMode;
    }
}
