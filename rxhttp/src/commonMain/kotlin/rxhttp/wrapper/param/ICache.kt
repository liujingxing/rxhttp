package rxhttp.wrapper.param

import rxhttp.wrapper.cache.CacheMode
import rxhttp.wrapper.cache.CacheStrategy

/**
 * - Author: liujingxing
 * - Date: 2026-12-11 18:04:21 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
interface ICache<P : Param<P>> {
    val cacheStrategy: CacheStrategy
    val cacheKey: String
    val cacheMode: CacheMode
    val cacheValidTime: Long
    // 使用调用方指定的缓存标识。
    fun setCacheKey(key: String?): P
    // 选择本次请求的缓存读写顺序。
    fun setCacheMode(mode: CacheMode): P
    // 设置允许复用缓存的最长时间。
    fun setCacheValidTime(millis: Long): P
}
