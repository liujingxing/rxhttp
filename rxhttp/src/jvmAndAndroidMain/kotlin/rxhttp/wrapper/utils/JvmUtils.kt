package rxhttp.wrapper.utils

/**
 * - Author: liujingxing
 * - Date: 2026-12-11 18:04:21 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */

// 按平台格式化规则替换地址占位符。
actual fun formatUrl(url: String, vararg args: Any?): String =
    // 没有格式化参数时保留 URL 的原始转义。
    if (args.isEmpty()) url else String.format(url, *args)
