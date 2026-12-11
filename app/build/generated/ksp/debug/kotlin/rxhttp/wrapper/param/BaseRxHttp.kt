package rxhttp.wrapper.`param`

import com.example.httpsender.parser.ResponseParser
import java.lang.reflect.Type
import kotlin.Suppress
import rxhttp.wrapper.CallFactory
import rxhttp.wrapper.ITag
import rxhttp.wrapper.parse.OkResponseParser
import rxhttp.wrapper.parse.Parser
import rxhttp.wrapper.utils.TypeUtil

/**
 * User: ljx
 * Date: 2020/4/11
 * Time: 18:15
 */
public abstract class BaseRxHttp : ITag, CallFactory {
    public companion object {
        @Suppress("UNCHECKED_CAST")
        public fun <T> wrapResponseParser(type: Type): Parser<T> {
            val actualType = TypeUtil.getActualType(type) ?: type
            val parser = ResponseParser<Any>(actualType)
            val actualParser = if (actualType == type) parser else OkResponseParser(parser)
            return actualParser as Parser<T>
        }
    }
}
