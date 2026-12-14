package rxhttp.wrapper.converter

import com.google.protobuf.ExtensionRegistryLite
import com.google.protobuf.InvalidProtocolBufferException
import com.google.protobuf.StringValue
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
class ProtoConverterTest {
    // 配置扩展注册表时仍应保留消息内容和媒体类型。
    @Test
    fun registryRoundTrip() {
        val converter = ProtoConverter(ExtensionRegistryLite.getEmptyRegistry())
        val value = StringValue.of("网络")
        val output = Buffer()
        assertEquals("application/x-protobuf", converter.convert(value).contentType().toString())
        converter.convert(value).writeTo(output)
        assertEquals(value, converter.convert<StringValue>(output.readByteArray().toResponseBody(), StringValue::class.java, false))
    }

    // 长度前缀声明两个字节却没有有效载荷，应保留协议解析异常。
    @Test
    fun truncatedMessage() {
        val error = assertThrows(RuntimeException::class.java) {
            ProtoConverter().convert<StringValue>(byteArrayOf(10, 2).toResponseBody(), StringValue::class.java, false)
        }
        assertTrue(error.cause is InvalidProtocolBufferException)
    }
}
