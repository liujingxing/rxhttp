package rxhttp.wrapper.converter

import com.alibaba.fastjson.parser.ParserConfig
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.Assert.*
import org.junit.Test

/**
 * - Author: liujingxing
 * - Date: 2026-12-14 16:23:59 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
class FastJsonConverterTest {
    // 确认非 ASCII 字段写为 UTF-8，字符串目标直接返回原文。
    @Test
    fun unicodeAndRawText() {
        val converter = FastJsonConverter.create()
        val buffer = Buffer()
        converter.convert(mapOf("name" to "苏州")).writeTo(buffer)
        val json = buffer.readUtf8()
        assertEquals("{\"name\":\"苏州\"}", json)
        assertEquals(json, converter.convert<String>(json.toResponseBody(), String::class.java, false))
    }

    // 配置缺失和服务端返回 JSON null 应分别在创建与解析阶段失败。
    @Test
    fun invalidInput() {
        assertThrows(NullPointerException::class.java) {
            FastJsonConverter.create(null as ParserConfig?)
        }
        assertThrows(IllegalStateException::class.java) {
            FastJsonConverter.create().convert<Int>("null".toResponseBody(), Int::class.javaObjectType, false)
        }
    }
}
