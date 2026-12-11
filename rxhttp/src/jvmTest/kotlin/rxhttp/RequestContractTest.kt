package rxhttp

import com.google.gson.JsonParser
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import okio.Buffer
import org.junit.Assert.*
import org.junit.Test
import rxhttp.wrapper.callback.IConverter
import rxhttp.wrapper.converter.GsonConverter
import rxhttp.wrapper.entity.KeyValuePair
import rxhttp.wrapper.param.Method
import rxhttp.wrapper.param.Param
import rxhttp.wrapper.utils.toAny
import java.math.BigInteger

/**
 * - Author: liujingxing
 * - Date: 2026-12-14 16:08:26 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
class RequestContractTest {
    private val url = "https://example.org/"

    // 路径段只编码一次，查询参数按键替换并保留无值字段。
    @Test
    fun pathAndQueryEncoding() {
        val param = Param.get(url + "{id}/{part}")
            .addPath("id", "汉/a%").addEncodedPath("part", "a%20b")
            .add("a", 1).addQuery("a", 2).setQuery("a", "x&y")
            .addEncodedQuery("b", "%2F").addQuery("flag", null)
        assertEquals(url + "%E6%B1%89%2Fa%25/a%20b?a=x%26y&b=%2F&flag", param.url)
        // 字面和编码形式都不能通过路径变量越过父目录。
        listOf(".", "..", "%2e%2e").forEach { segment ->
            assertThrows(IllegalArgumentException::class.java) {
                Param.get(url + "{id}").addEncodedPath("id", segment).httpUrl
            }
        }
    }

    // 覆盖六种动词、区间上限回退及大小写无关的请求头覆盖。
    @Test
    fun methodsAndHeaders() {
        val methods = listOf(Param.get(url), Param.head(url), Param.postJson(url),
            Param.putForm(url), Param.patchBody(url), Param.deleteJsonArray(url))
        assertEquals(Method.values().toSet(), methods.map { it.method }.toSet())
        val param = Param.head(url).addHeader("X", "a").setHeader("x", "b")
            .setRangeHeader(5, 3).setAssemblyEnabled(false)
        assertEquals(listOf("b"), param.headers!!.values("X"))
        assertEquals("bytes=5-", param.getHeader("Range"))
        assertEquals("bytes=1-5", Param.get(url).setRangeHeader(1, 5).getHeader("Range"))
        assertNull(param.buildRequest().body)
        assertFalse(param.isAssemblyEnabled())
    }

    // 同名字段按键替换，文件部分加入后切换为分段表单。
    @Test
    fun formAndMultipart() {
        val form = Param.postForm(url).add("a", "old").set("a", "a&b")
            .addEncoded("b", "%2F").add("ignored", null)
        val out = Buffer()
        form.requestBody.writeTo(out)
        assertEquals("a=a%26b&b=%2F", out.readUtf8())
        assertEquals(KeyValuePair("a", 1), KeyValuePair("a", 2, true))
        form.addPart(MultipartBody.Part.createFormData("c", "x"))
        assertTrue(form.isMultipart())
        assertEquals(3, (form.requestBody as MultipartBody).size)
        val raw = "raw".toRequestBody()
        assertSame(raw, Param.postBody(url).setBody(raw).getRequestBody())
    }

    // 通过请求标签指定转换器，校验对象、数组以及超长整数的精度。
    @Test
    fun jsonBodyAndNumericPrecision() {
        val converter = GsonConverter.create()
        val obj = Param.postJson(url).tag(IConverter::class.java, converter).add("x", 1)
        val array = Param.postJsonArray(url).tag(IConverter::class.java, converter).add("a")
        val buffer = Buffer()
        obj.buildRequest().body!!.writeTo(buffer)
        assertEquals("""{"x":1}""", buffer.readUtf8())
        array.buildRequest().body!!.writeTo(buffer)
        assertEquals("""["a"]""", buffer.readUtf8())
        val data = JsonParser.parseString("""{"k":[9223372036854775808,true,null]}""").toAny()
        assertEquals(mapOf("k" to listOf(BigInteger("9223372036854775808"), true, null)), data)
    }
}
