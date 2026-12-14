package rxhttp.wrapper.utils

import okio.Buffer


/**
 * User: ljx
 * Date: 2021/10/24
 * Time: 21:25
 */
private val HEX_DIGITS =
    charArrayOf('0', '1', '2', '3', '4', '5', '6', '7', '8', '9', 'A', 'B', 'C', 'D', 'E', 'F')

private const val PATH_SEGMENT_ALWAYS_ENCODE_SET = " \"<>^`{}|\\?#"

// 按路径段规则执行百分号编码。
internal fun String.canonicalizeForPath(alreadyEncoded: Boolean): String {
    var codePoint: Int
    var i = 0
    val limit = length
    while (i < limit) {
        codePoint = codePointAt(i)
        // 转义路径保留字符并保护未编码的分隔符。
        if (codePoint < 0x20 ||
            codePoint >= 0x7f ||
            codePoint.toChar() in PATH_SEGMENT_ALWAYS_ENCODE_SET ||
            !alreadyEncoded && (codePoint == '/'.code || codePoint == '%'.code)
        ) {
            // Slow path: the character at i requires encoding!
            val out = Buffer()
            out.writeUtf8(this, 0, i)
            out.canonicalizeForPath(this, i, limit, alreadyEncoded)
            return out.readUtf8()
        }
        i += Character.charCount(codePoint)
    }

    // Fast path: no characters required encoding.
    return this
}

// 按路径段规则执行百分号编码。
private fun Buffer.canonicalizeForPath(
    input: String,
    pos: Int,
    limit: Int,
    alreadyEncoded: Boolean
) {
    var utf8Buffer: Buffer? = null // Lazily allocated.
    var codePoint: Int
    var i = pos
    while (i < limit) {
        codePoint = input.codePointAt(i)
        // 已编码的输入中跳过无效空白。
        if (alreadyEncoded && (codePoint == '\t'.code || codePoint == '\n'.code ||
                codePoint == '\u000c'.code || codePoint == '\r'.code)
        ) {
            // Skip this character.
        // 转义路径保留字符并保护未编码的分隔符。
        } else if (codePoint < 0x20 ||
            codePoint >= 0x7f ||
            codePoint.toChar() in PATH_SEGMENT_ALWAYS_ENCODE_SET ||
            !alreadyEncoded && (codePoint == '/'.code || codePoint == '%'.code)
        ) {
            // Percent encode this character.
            // 首次转义时才分配UTF8缓冲区。
            if (utf8Buffer == null) {
                utf8Buffer = Buffer()
            }
            utf8Buffer.writeUtf8CodePoint(codePoint)
            // 按 UTF-8 字节而非字符编码，确保多字节路径段可以还原。
            while (!utf8Buffer.exhausted()) {
                val b: Int = utf8Buffer.readByte().toInt() and 0xff
                writeByte('%'.code)
                writeByte(HEX_DIGITS[b shr 4 and 0xf].code)
                writeByte(HEX_DIGITS[b and 0xf].code)
            }
        } else {
            // This character doesn't need encoding. Just copy it over.
            writeUtf8CodePoint(codePoint)
        }
        i += Character.charCount(codePoint)
    }
}