package rxhttp.wrapper.entity

import rxhttp.wrapper.utils.wrapType
import java.lang.reflect.ParameterizedType
import java.lang.reflect.Type

open class ParameterizedTypeImpl(
    private val ownerType: Type?,
    private val rawType: Type,
    private vararg val actualTypeArguments: Type,
) : ParameterizedType {
    constructor(rawType: Type, actualType: Type) : this(null, rawType, actualType)

    final override fun getActualTypeArguments(): Array<out Type> = actualTypeArguments
    final override fun getOwnerType(): Type? = ownerType
    final override fun getRawType(): Type = rawType

    companion object {
        @JvmStatic
        fun get(rawType: Type, vararg types: Type): ParameterizedType {
            var lastType = types[types.size - 1].wrapType
            for (i in types.size - 2 downTo 0) {
                lastType = ParameterizedTypeImpl(types[i], lastType)
            }
            return ParameterizedTypeImpl(rawType, lastType)
        }

        @JvmStatic
        fun getParameterized(rawType: Type, vararg types: Type): ParameterizedType {
            val newTypes = Array(types.size) { types[it].wrapType }
            return ParameterizedTypeImpl(null, rawType, *newTypes)
        }
    }
}
