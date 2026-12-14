package rxhttp.wrapper.intercept

import okhttp3.Interceptor
import okhttp3.Request
import okhttp3.Response
import rxhttp.RxHttpPlugins
import rxhttp.wrapper.OkHttpCompat
import rxhttp.wrapper.cache.CacheMode
import rxhttp.wrapper.cache.CacheStrategy
import rxhttp.wrapper.cache.InternalCache
import rxhttp.wrapper.exception.CacheReadFailedException
import java.io.IOException

/**
 * User: ljx
 * Date: 2020/9/3
 * Time: 17:58
 */
class CacheInterceptor(
    private val cacheStrategy: CacheStrategy
) : Interceptor {

    private val cache: InternalCache by lazy { RxHttpPlugins.getCacheOrThrow() }  //缓存读取

    // 按策略协调缓存读取、网络请求和失败回退。
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val cacheResponse = beforeReadCache(request)
        // 命中缓存时免去网络请求。
        if (cacheResponse != null) return cacheResponse  //缓存有效，直接返回
        try {
            //发起请求
            val response = chain.proceed(request)
            // 纯网络模式不保存响应。
            return if (!cacheModeIs(CacheMode.ONLY_NETWORK)) {
                //非ONLY_NETWORK模式下,请求成功，写入缓存
                cache.put(response, cacheStrategy.cacheKey)
            } else {
                response
            }
        } catch (e: Throwable) {
            var networkResponse: Response? = null
            // 网络失败时按策略尝试缓存。
            if (cacheModeIs(CacheMode.REQUEST_NETWORK_FAILED_READ_CACHE)) {
                //请求失败，读取缓存
                networkResponse = getCacheResponse(request, cacheStrategy.cacheValidTime)
            }
            return networkResponse ?: throw e
        }
    }

    // 按策略决定是否先读缓存。
    private fun beforeReadCache(request: Request): Response? {
        // 预读缓存仅用于缓存优先策略。
        return if (cacheModeIs(CacheMode.ONLY_CACHE, CacheMode.READ_CACHE_FAILED_REQUEST_NETWORK)) {
            //读取缓存
            val cacheResponse = getCacheResponse(request, cacheStrategy.cacheValidTime)
            // 缓存未命中时检查是否允许联网。
            if (cacheResponse == null) {
                // 仅缓存模式下未命中即失败。
                if (cacheModeIs(CacheMode.ONLY_CACHE)) throw CacheReadFailedException("Cache read failed")
                return null
            }
            cacheResponse
        } else null
    }

    // 检查当前策略是否属于指定模式。
    private fun cacheModeIs(vararg cacheModes: CacheMode): Boolean {
        val cacheMode = cacheStrategy.cacheMode
        return cacheModes.any { it == cacheMode }
    }

    // 获取尚未过期的缓存响应。
    @Throws(IOException::class)
    private fun getCacheResponse(request: Request, validTime: Long): Response? {
        val cacheResponse = cache[request, cacheStrategy.cacheKey]
        // 读取到条目后仍需检查有效期。
        return if (cacheResponse != null) {
            // Verify cache validity
            val receivedTime = OkHttpCompat.receivedResponseAtMillis(cacheResponse)
            // 永久有效或未过期的响应才可复用。
            if (validTime == Long.MAX_VALUE || System.currentTimeMillis() - receivedTime <= validTime)
                cacheResponse
            else
                null //Cache expired, return null
        } else null
    }
}