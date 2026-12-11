package rxhttp.wrapper.utils

private val formatSpecifier = Regex("%(?:(\\d+)\\$)?([sdxXf%])")

actual fun formatUrl(url: String, vararg args: Any?): String {
    if (args.isEmpty()) return url
    var implicit = 0
    return formatSpecifier.replace(url) { match ->
        val type = match.groupValues[2]
        if (type == "%") return@replace "%"
        val index = match.groupValues[1].toIntOrNull()?.minus(1) ?: implicit++
        require(index in args.indices) { "Missing URL format argument for ${match.value}" }
        val value = args[index]
        when (type) {
            "s" -> value.toString()
            "d" -> (value as Number).toLong().toString()
            "x" -> (value as Number).toLong().toString(16)
            "X" -> (value as Number).toLong().toString(16).uppercase()
            else -> (value as Number).toDouble().toString()
        }
    }
}
