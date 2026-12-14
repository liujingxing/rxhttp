package rxhttp

import io.ktor.http.HeadersBuilder
import io.ktor.http.HttpMethod
import io.ktor.util.AttributeKey
import io.ktor.http.content.TextContent
import org.junit.Assert.*
import org.junit.Test
import rxhttp.wrapper.cache.CacheMode
import rxhttp.wrapper.param.FormParam
import rxhttp.wrapper.param.ICache
import rxhttp.wrapper.param.IHeaders
import rxhttp.wrapper.param.IParam
import rxhttp.wrapper.param.IPart
import rxhttp.wrapper.param.Param
import rxhttp.wrapper.utils.BuildUtil

/**
 * - Author: liujingxing
 * - Date: 2026-12-14 16:08:26 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
class RequestContractTest {
    private val url = "https://example.org/"

    // 同一表单经四种接口操作，链式调用仍返回原对象并共享请求状态。
    @Test
    fun parameterInterfacesShareState() {
        val form = Param.postForm(url)
        val params: IParam<FormParam> = form
        val headers: IHeaders<FormParam> = form
        val cache: ICache<FormParam> = form
        val parts: IPart<FormParam> = form
        assertSame(form, params.addQuery("q", "a b"))
        assertEquals(url + "?q=a%20b", form.url)
        assertSame(form, headers.setRangeHeader(5))
        assertEquals("bytes=5-", headers.headers["Range"])
        assertSame(form, headers.setRangeHeader(1, 3))
        assertEquals("bytes=1-3", form.getHeader("Range"))
        form.setRangeHeader(5, connectLastProgress = true)
        assertEquals("bytes=5-", headers.getHeader("Range"))
        headers.setRangeHeader(-1)
        assertNull(form.getHeader("Range"))
        assertSame(form, cache.setCacheMode(CacheMode.ONLY_CACHE))
        assertEquals(CacheMode.ONLY_CACHE, form.cacheMode)
        assertThrows(IllegalArgumentException::class.java) { cache.setCacheValidTime(0) }
        assertSame(form, parts.addPart(BuildUtil.part(BuildUtil.create(null, "text"))))
        assertTrue(form.isMultipart())
    }

    // Kotlin 默认实参不能替代 Java 调用方依赖的显式重载。
    @Test
    fun javaRangeOverloads() {
        val long = java.lang.Long.TYPE
        val param = Param::class.java
        assertEquals(param, param.getMethod("setRangeHeader", long).returnType)
        assertEquals(param, param.getMethod("setRangeHeader", long, long).returnType)
        assertEquals(param, param.getMethod("setRangeHeader", long, long, java.lang.Boolean.TYPE).returnType)
    }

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
                Param.get(url + "{id}").addEncodedPath("id", segment).getHttpUrl()
            }
        }
    }

    // 覆盖六种动词、区间上限回退及大小写无关的请求头覆盖。
    @Test
    fun methodsAndHeaders() {
        val methods = listOf(Param.get(url), Param.head(url), Param.postJson(url),
            Param.putForm(url), Param.patchBody(url), Param.deleteJsonArray(url))
        assertEquals(
            listOf(HttpMethod.Get, HttpMethod.Head, HttpMethod.Post, HttpMethod.Put, HttpMethod.Patch, HttpMethod.Delete),
            methods.map { it.method },
        )
        val param = Param.head(url).addHeader("X", "a").setHeader("x", "b")
            .setRangeHeader(5, 3).setAssemblyEnabled(false)
        assertEquals(listOf("b"), param.headers.getAll("X"))
        assertEquals("bytes=5-", param.getHeader("Range"))
        assertEquals("bytes=1-5", Param.get(url).setRangeHeader(1, 5).getHeader("Range"))
        assertNull(param.getRequestBody())
        assertFalse(param.isAssemblyEnabled())
    }

    // 链式 API 和 Ktor 共用请求头与属性，已构建的请求不受后续修改影响。
    @Test
    fun ktorBuilderAndParamShareState() {
        val key = AttributeKey<Int>("ItemId")
        val param = Param.get(url).addHeader("X", "one").attribute(key, 7)
        val builder = param.getRequestBuilder()
        assertSame(param.headersBuilder, builder.headers)
        builder.headers.append("X", "two")
        val first = param.buildRequest()
        val other = HeadersBuilder().apply { append("Y", "new") }
        param.setHeadersBuilder(other).attribute(key, null)
        other.append("Y", "extra")
        assertEquals(listOf("one", "two"), first.headers.getAll("X"))
        assertEquals(7, first.attributes[key])
        assertNull(builder.attributes.getOrNull(key))
        assertNull(param.getHeader("X"))
        assertEquals(listOf("new"), param.headers.getAll("Y"))
    }

    // 正文参与缓存键，流式上传只有显式开启缓存时才要求自定义键。
    @Test
    fun bodyCacheKeysIncludeMethodAndPayload() {
        val first = Param.postBody(url).setBody(mapOf("id" to 1))
        assertEquals(first.cacheKey, Param.postBody(url).setBody(mapOf("id" to 1)).cacheKey)
        assertNotEquals(first.cacheKey, Param.postBody(url).setBody(mapOf("id" to 2)).cacheKey)
        assertNotEquals(first.cacheKey, Param.putBody(url).setBody(mapOf("id" to 1)).cacheKey)
        val binary = Param.postBody(url).setBody(byteArrayOf(0, 1))
        assertNotEquals(binary.cacheKey, Param.postBody(url).setBody(byteArrayOf(0, 2)).cacheKey)
        val file = Param.postBody(url).setBody(BuildUtil.fileBody("not-opened", null))
        file.buildRequest()
        file.setCacheMode(CacheMode.ONLY_CACHE)
        assertThrows(IllegalStateException::class.java) { file.buildRequest() }
        file.setCacheKey("file-v1").buildRequest()
        assertEquals("file-v1", file.cacheKey)
    }

    // 同名字段按键替换，文件部分加入后切换为分段表单。
    @Test
    fun formAndMultipart() {
        val form = Param.postForm(url).add("a", "old").set("a", "a&b")
            .addEncoded("b", "%2F").add("ignored", null)
        assertEquals("a=a%26b&b=%2F", (form.getRequestBody() as TextContent).text)
        val raw = BuildUtil.create(null, "raw")
        form.addPart(BuildUtil.part(raw))
        assertTrue(form.isMultipart())
        assertEquals(2, form.bodyParam.size)
        assertEquals(1, form.partList.size)
        assertSame(raw, Param.postBody(url).setBody(raw).getRequestBody())
    }
}
