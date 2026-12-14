package rxhttp.wrapper.converter

import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.Assert.*
import org.junit.Test
import org.simpleframework.xml.Element
import org.simpleframework.xml.Root

/**
 * - Author: liujingxing
 * - Date: 2026-12-14 16:23:59 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
class XmlConverterTest {
    @Root(name = "item")
    class Item {
        @field:Element
        lateinit var text: String
    }

    // 对比严格和宽松模式对新增服务端字段的处理。
    @Test
    fun unknownElement() {
        val xml = "<item><text>ok</text><other>1</other></item>"
        assertThrows(RuntimeException::class.java) {
            XmlConverter.create().convert<Item>(xml.toResponseBody(), Item::class.java, false)
        }
        val item = XmlConverter.createNonStrict().convert<Item>(xml.toResponseBody(), Item::class.java, false)
        assertEquals("ok", item.text)
    }

    // 对象写入请求体再读回时必须还原特殊字符。
    @Test
    fun escapedText() {
        val item = Item()
        item.text = "A&B"
        val output = Buffer()
        val converter = XmlConverter.create()
        converter.convert(item).writeTo(output)
        val copy = converter.convert<Item>(output.readUtf8().toResponseBody(), Item::class.java, false)
        assertEquals(item.text, copy.text)
    }
}
