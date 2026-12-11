package rxhttp.wrapper.http

internal actual fun decodeText(bytes: ByteArray, charset: String?): String =
    if (charset == null) bytes.decodeToString() else bytes.toString(charset(charset))
