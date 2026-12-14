package rxhttp.wrapper.entity

import java.lang.reflect.ParameterizedType
import java.lang.reflect.Type
import rxhttp.wrapper.utils.wrapType

/**
 * - Author: liujingxing
 * - Date: 2026-12-11 18:04:21 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
class ParameterizedTypeImpl(
    private val owner: Type?,
    private val raw: Type,
    vararg arguments: Type,
) : ParameterizedType {
    private val arguments = arguments.toList()

    constructor(raw: Type, argument: Type) : this(null, raw, argument)

    // 返回声明嵌套类型的外部类型。
    override fun getOwnerType(): Type? = owner
    // 返回擦除泛型参数后的原始类型。
    override fun getRawType(): Type = raw
    // 返回类型参数副本，避免外部修改内部状态。
    override fun getActualTypeArguments(): Array<Type> = arguments.toTypedArray()

    // 比较参与对象判等的标识字段。
    override fun equals(other: Any?): Boolean = other is ParameterizedType &&
        owner == other.ownerType && raw == other.rawType && arguments == other.actualTypeArguments.toList()
    // 按与判等一致的字段计算散列值。
    override fun hashCode(): Int = (owner?.hashCode() ?: 0) xor raw.hashCode() xor arguments.hashCode()

    companion object {
        // 构造包含实际类型参数的反射类型。
        @JvmStatic fun get(raw: Type, vararg types: Type): ParameterizedType {
            require(types.isNotEmpty()) { "At least one type is required" }
            val innermost = wrap(types.last())
            val nested = types.dropLast(1).asReversed().fold(innermost) { value, type ->
                ParameterizedTypeImpl(type, value)
            }
            return ParameterizedTypeImpl(raw, nested)
        }

        // 创建供 JVM 反序列化使用的参数化类型。
        @JvmStatic fun getParameterized(raw: Type, vararg types: Type): ParameterizedType =
            ParameterizedTypeImpl(null, raw, *types.map(::wrap).toTypedArray())

        // 将基本类型实参规范化为包装类型。
        private fun wrap(type: Type): Type = type.wrapType
    }
}
