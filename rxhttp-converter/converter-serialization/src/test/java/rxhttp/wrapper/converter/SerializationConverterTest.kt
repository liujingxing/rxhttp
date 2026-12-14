package rxhttp.wrapper.converter

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.Test
import rxhttp.wrapper.entity.ParameterizedTypeImpl
import org.junit.Assert.*

/**
 * - Author: liujingxing
 * - Date: 2026-12-14 16:23:59 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
class SerializationConverterTest {
    // 通过运行时类型恢复泛型列表，并校验标量编码结果。
    @Test
    fun genericResult() {
        val converter = Json.asConverter()
        val type = ParameterizedTypeImpl.getParameterized(List::class.java, Int::class.javaObjectType)
        assertEquals(listOf(1, 2), converter.convert<List<Int>>("[1,2]".toResponseBody(), type, false))
        val output = Buffer()
        converter.convert(42).writeTo(output)
        assertEquals("42", output.readUtf8())
    }

    // 字符串目标保留原文，数值目标必须通过格式校验。
    @Test
    fun rawTextAndInvalidNumber() {
        val converter = Json.asConverter()
        assertEquals("plain", converter.convert<String>("plain".toResponseBody(), String::class.java, false))
        assertThrows(SerializationException::class.java) {
            converter.convert<Int>("plain".toResponseBody(), Int::class.javaObjectType, false)
        }
    }
}
