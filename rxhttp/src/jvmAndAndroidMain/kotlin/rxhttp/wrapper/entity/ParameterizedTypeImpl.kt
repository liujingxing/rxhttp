package rxhttp.wrapper.entity

import java.lang.reflect.ParameterizedType
import java.lang.reflect.Type
import rxhttp.wrapper.utils.Utils

class ParameterizedTypeImpl(
    private val owner: Type?,
    private val raw: Type,
    vararg arguments: Type,
) : ParameterizedType {
    private val arguments = arguments.toList()

    constructor(raw: Type, argument: Type) : this(null, raw, argument)

    override fun getOwnerType(): Type? = owner
    override fun getRawType(): Type = raw
    override fun getActualTypeArguments(): Array<Type> = arguments.toTypedArray()

    override fun equals(other: Any?): Boolean = other is ParameterizedType &&
        owner == other.ownerType && raw == other.rawType && arguments == other.actualTypeArguments.toList()
    override fun hashCode(): Int = (owner?.hashCode() ?: 0) xor raw.hashCode() xor arguments.hashCode()

    companion object {
        @JvmStatic fun get(raw: Type, vararg types: Type): ParameterizedType {
            require(types.isNotEmpty()) { "At least one type is required" }
            val innermost = wrap(types.last())
            val nested = types.dropLast(1).asReversed().fold(innermost) { value, type ->
                ParameterizedTypeImpl(type, value)
            }
            return ParameterizedTypeImpl(raw, nested)
        }

        @JvmStatic fun getParameterized(raw: Type, vararg types: Type): ParameterizedType =
            ParameterizedTypeImpl(null, raw, *types.map(::wrap).toTypedArray())

        private fun wrap(type: Type): Type = Utils.getWrapType(type)
    }
}
