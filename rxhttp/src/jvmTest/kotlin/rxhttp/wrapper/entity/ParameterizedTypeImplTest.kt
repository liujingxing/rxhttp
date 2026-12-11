package rxhttp.wrapper.entity

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test
import rxhttp.wrapper.utils.wrapType

/**
 * - Author: liujingxing
 * - Date: 2026-12-14 16:35:35 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
class
ParameterizedTypeImplTest {
    private val primitives = listOf(
        Boolean::class, Char::class, Byte::class, Short::class, Int::class,
        Long::class, Float::class, Double::class, Void::class
    )

    // 基本类型需要装箱，引用、数组和已有泛型实例保持原样。
    @Test
    fun testWrapType() {
        for (type in primitives) {
            assertEquals(type.javaObjectType, checkNotNull(type.javaPrimitiveType).wrapType)
            assertSame(type.javaObjectType, type.javaObjectType.wrapType)
        }
        assertSame(String::class.java, String::class.java.wrapType)
        assertSame(IntArray::class.java, IntArray::class.java.wrapType)
        val type = ParameterizedTypeImpl.get(List::class.java, String::class.java)
        assertSame(type, type.wrapType)
    }

    // 验证列表中的每一种基本类型参数都被装箱。
    @Test
    fun testGet() {
        for (type in primitives) {
            val list = ParameterizedTypeImpl.get(List::class.java, checkNotNull(type.javaPrimitiveType))
            assertEquals(type.javaObjectType, list.actualTypeArguments.single())
            assertEquals(List::class.java, list.rawType)
        }
    }

    // 并列的键值类型应按声明顺序装箱。
    @Test
    fun getParameterized() {
        val map = ParameterizedTypeImpl.getParameterized(Map::class.java, Int::class.java, Long::class.java)
        assertArrayEquals(arrayOf(Int::class.javaObjectType, Long::class.javaObjectType), map.actualTypeArguments)
        assertEquals(Map::class.java, map.rawType)
    }
}
