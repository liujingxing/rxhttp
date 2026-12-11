package rxhttp.wrapper.parse

import java.lang.reflect.Type

internal actual fun platformBinaryDecoder(type: Type): ((ByteArray) -> Any?)? = null
