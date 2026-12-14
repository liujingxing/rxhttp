package rxhttp.wrapper.converter

import com.fasterxml.jackson.core.JsonProcessingException
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.Assert.*
import org.junit.Test
import rxhttp.wrapper.entity.ParameterizedTypeImpl

/**
 * - Author: liujingxing
 * - Date: 2026-12-14 16:23:59 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
class JacksonConverterTest {
    // 使用运行时泛型约束数字类型，避免集合元素被默认解析成 Integer。
    @Test
    fun typedList() {
        val converter = JacksonConverter.create()
        val type = ParameterizedTypeImpl.getParameterized(List::class.java, Long::class.javaObjectType)
        val values = converter.convert<List<Long>>("[1,2]".toResponseBody(), type, false)
        assertEquals(listOf(1L, 2L), values)
        val output = Buffer()
        converter.convert(values).writeTo(output)
        assertEquals("[1,2]", output.readUtf8())
    }

    // 格式损坏和成功解析出空值对应不同的异常。
    @Test
    fun invalidDocuments() {
        val converter = JacksonConverter.create()
        assertThrows(JsonProcessingException::class.java) {
            converter.convert<Int>("[".toResponseBody(), Int::class.javaObjectType, false)
        }
        assertThrows(IllegalStateException::class.java) {
            converter.convert<Int>("null".toResponseBody(), Int::class.javaObjectType, false)
        }
    }
}
