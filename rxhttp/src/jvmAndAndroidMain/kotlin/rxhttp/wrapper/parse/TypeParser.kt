package rxhttp.wrapper.parse

import rxhttp.wrapper.utils.TypeUtil
import java.lang.reflect.Type

abstract class TypeParser<T> : Parser<T> {
    @JvmField
    protected val types: Array<out Type>

    constructor() {
        types = TypeUtil.getActualTypeParameters(javaClass)
    }

    protected constructor(vararg types: Type) {
        this.types = types
    }
}
