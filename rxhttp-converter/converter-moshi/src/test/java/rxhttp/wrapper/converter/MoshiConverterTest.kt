package rxhttp.wrapper.converter

import com.squareup.moshi.JsonDataException
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.Assert.*
import org.junit.Test
import rxhttp.wrapper.entity.KeyValuePair

/**
 * - Author: liujingxing
 * - Date: 2026-12-14 16:23:59 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
class MoshiConverterTest {
    // 默认忽略未知字段，严格适配器需拒绝，且不能改变原始转换器。
    @Test
    fun strictAndDefault() {
        val converter = MoshiConverter.create()
        val json = "{\"key\":\"id\",\"extra\":true}"
        assertThrows(JsonDataException::class.java) {
            converter.failOnUnknown().convert<KeyValuePair>(json.toResponseBody(), KeyValuePair::class.java, false)
        }
        val item = converter.convert<KeyValuePair>("\uFEFF$json".toResponseBody(), KeyValuePair::class.java, false)
        assertEquals("id", item.key)
    }

    // 仅开启空值序列化的副本应保留空字段。
    @Test
    fun explicitNulls() {
        val converter = MoshiConverter.create()
        val output = Buffer()
        converter.convert(KeyValuePair("id", null)).writeTo(output)
        assertFalse(output.readUtf8().contains("value"))
        converter.withNullSerialization().convert(KeyValuePair("id", null)).writeTo(output)
        assertTrue(output.readUtf8().contains("\"value\":null"))
    }
}
