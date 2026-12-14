package rxhttp

import com.example.httpsender.entity.NewsDataXml
import com.google.protobuf.StringValue
import kotlinx.serialization.json.Json
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.Assert.*
import org.junit.Test
import rxhttp.wrapper.callback.IConverter
import rxhttp.wrapper.converter.*

/**
 * - Author: liujingxing
 * - Date: 2026-12-14 16:09:46 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
class ConverterContractTest {
    // 使用同一标量契约检查各 JSON 库的数字解析和请求体输出。
    @Test
    fun jsonRoundTrip() {
        val converters = listOf<IConverter>(GsonConverter.create(), FastJsonConverter.create(),
            JacksonConverter.create(), MoshiConverter.create(), Json.asConverter())
        converters.forEach { converter ->
            val buffer = Buffer()
            converter.convert(42)!!.writeTo(buffer)
            assertEquals(converter.javaClass.name, "42", buffer.readUtf8())
            val result = converter.convert<Int>("42".toResponseBody(), Int::class.javaObjectType, false)
            assertEquals(converter.javaClass.name, 42, result)
        }
    }

    // 在字节流中保留非 ASCII 文本，并拒绝非消息类型。
    @Test
    fun protobufRoundTrip() {
        val message = StringValue.of("示例")
        val proto = ProtoConverter()
        val bytes = Buffer()
        proto.convert(message).writeTo(bytes)
        assertEquals(message, proto.convert<StringValue>(
            bytes.readByteArray().toResponseBody(), StringValue::class.java, false))
        assertThrows(IllegalArgumentException::class.java) {
            proto.convert<String>("".toResponseBody(), String::class.java, false)
        }
        assertNull(proto.convert("plain"))
    }

    // 根节点属性、内联子节点以及转义字符应按 XML 注解恢复。
    @Test
    fun xmlAttributes() {
        val text = """<body copyright="rx"><route tag="1" title="A&amp;B"/></body>"""
        val data = XmlConverter.create().convert<NewsDataXml>(
            text.toResponseBody(), NewsDataXml::class.java, false)
        assertEquals("rx", data.copyright)
        assertEquals("1", data.newsXmls.single().tag)
        assertEquals("A&B", data.newsXmls.single().title)
    }
}
