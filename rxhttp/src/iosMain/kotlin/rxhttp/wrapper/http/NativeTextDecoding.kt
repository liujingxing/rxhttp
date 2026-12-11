package rxhttp.wrapper.http

import io.ktor.utils.io.charsets.Charset
import io.ktor.utils.io.charsets.decode
import kotlinx.io.Buffer

internal actual fun decodeText(bytes: ByteArray, charset: String?): String =
    if (charset == null) bytes.decodeToString() else Charset.forName(charset).newDecoder().decode(Buffer().apply { write(bytes) })
