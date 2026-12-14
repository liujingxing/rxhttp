package rxhttp.wrapper.cache

/**
 * - Author: liujingxing
 * - Date: 2026-12-11 18:04:21 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
enum class CacheMode {
    ONLY_NETWORK,
    ONLY_CACHE,
    NETWORK_SUCCESS_WRITE_CACHE,
    READ_CACHE_FAILED_REQUEST_NETWORK,
    REQUEST_NETWORK_FAILED_READ_CACHE,
}
