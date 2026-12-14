package rxhttp.wrapper.utils

/**
 * - Author: liujingxing
 * - Date: 2026-12-11 18:04:21 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */

private val formatSpecifier = Regex("%(?:(\\d+)\\$)?([sdxXf%])")

// 按平台格式化规则替换地址占位符。
actual fun formatUrl(url: String, vararg args: Any?): String {
    // 无格式参数时保留 URL 中已有的百分号。
    if (args.isEmpty()) return url
    var implicit = 0
    return formatSpecifier.replace(url) { match ->
        val type = match.groupValues[2]
        // 双百分号表示字面值。
        if (type == "%") return@replace "%"
        val index = match.groupValues[1].toIntOrNull()?.minus(1) ?: implicit++
        require(index in args.indices) { "Missing URL format argument for ${match.value}" }
        val value = args[index]
        // 按占位符类型解析参数。
        when (type) {
            "s" -> value.toString()
            "d" -> (value as Number).toLong().toString()
            "x" -> (value as Number).toLong().toString(16)
            "X" -> (value as Number).toLong().toString(16).uppercase()
            else -> (value as Number).toDouble().toString()
        }
    }
}
