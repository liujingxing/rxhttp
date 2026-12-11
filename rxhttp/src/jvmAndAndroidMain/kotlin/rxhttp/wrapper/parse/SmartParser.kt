package rxhttp.wrapper.parse

import okhttp3.Response
import rxhttp.wrapper.utils.Converter
import rxhttp.wrapper.utils.TypeUtil
import java.io.IOException
import java.lang.reflect.Type

open class SmartParser<T> : TypeParser<T> {
    protected constructor() : super()
    constructor(type: Type) : super(type)

    @Throws(IOException::class)
    override fun onParse(response: Response): T = Converter.convert(response, types[0])

    companion object {
        @JvmStatic
        @Suppress("UNCHECKED_CAST")
        fun <T> wrap(type: Type): Parser<T> {
            val actualType = TypeUtil.getActualType(type) ?: type
            val parser = SmartParser<T>(actualType)
            return if (actualType === type) parser else OkResponseParser(parser) as Parser<T>
        }
    }
}
