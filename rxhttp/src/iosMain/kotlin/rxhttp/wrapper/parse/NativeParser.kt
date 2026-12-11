package rxhttp.wrapper.parse

import kotlin.reflect.KType

actual object SmartParser {
    actual fun <T> wrap(type: KType): Parser<T> = kTypeParser(type)
}
