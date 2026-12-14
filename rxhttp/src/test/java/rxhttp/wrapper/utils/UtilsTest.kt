package rxhttp.wrapper.utils

import org.junit.Assert.assertSame
import org.junit.Test
import java.lang.reflect.ParameterizedType
import java.lang.reflect.Type

/**
 * - Author: liujingxing
 * - Date: 2026-12-14 16:35:35 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
class UtilsTest {
    // 通过方法签名保留 JVM 上的上下界通配符和泛型数组。
    private interface GenericTypes<T : Number> {
        // 返回带上界的列表。
        fun upperBound(): List<@JvmWildcard Number>

        // 返回带下界的列表。
        fun lowerBound(): MutableList<in Int>

        // 返回尚未具体化的数组类型。
        fun genericArray(): Array<T>
    }

    // 逐一核对基本类型的装箱结果，其余 Type 必须保留同一实例。
    @Test
    fun wrapTypeMatchesLegacyImplementation() {
        val types = mutableListOf<Type>(
            Any::class.java, String::class.java, List::class.java, Unit::class.java,
            Array<String>::class.java, Array<IntArray>::class.java, GenericTypes::class.java.typeParameters.single(),
            GenericTypes::class.java.getDeclaredMethod("genericArray").genericReturnType
        )
        for (type in listOf(Boolean::class, Char::class, Byte::class, Short::class, Int::class,
            Float::class, Long::class, Double::class, Void::class)) {
            val primitive = checkNotNull(type.javaPrimitiveType)
            assertSame(type.javaObjectType, primitive.wrapType)
            types.add(type.javaObjectType)
            // void 没有对应的数组类型。
            if (primitive != Void.TYPE) {
                types.add(java.lang.reflect.Array.newInstance(primitive, 0).javaClass)
            }
        }
        for (name in listOf("upperBound", "lowerBound")) {
            val type = GenericTypes::class.java.getDeclaredMethod(name).genericReturnType as ParameterizedType
            types.add(type)
            types.add(type.actualTypeArguments.single())
        }
        types.add(object : Type {})
        for (type in types) {
            assertSame("Non-primitive Type must stay unchanged: $type", type, type.wrapType)
        }
    }
}
