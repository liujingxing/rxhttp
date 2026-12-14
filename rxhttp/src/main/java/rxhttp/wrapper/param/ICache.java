package rxhttp.wrapper.param;

import rxhttp.wrapper.cache.CacheMode;
import rxhttp.wrapper.cache.CacheStrategy;

/**
 * User: ljx
 * Date: 2019-12-15
 * Time: 14:08
 */
public interface ICache<P extends Param<P>> {

    // 指定当前请求的缓存键。
    P setCacheKey(String cacheKey);

    // 设置缓存有效时长。
    P setCacheValidTime(long cacheTime);

    // 设置缓存读写模式。
    P setCacheMode(CacheMode cacheMode);

    // 获取请求使用的缓存策略。
    CacheStrategy getCacheStrategy();

    // 获取当前请求的缓存键。
    String getCacheKey();

    // 读取缓存有效时长。
    long getCacheValidTime();

    // 获取缓存读写模式。
    CacheMode getCacheMode();

}
