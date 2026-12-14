package com.rxhttp.compiler

import org.junit.Assert.assertEquals
import org.junit.Test
import rxhttp.wrapper.param.RxHttp

class KspProcessorTest {

    // 验证生成的工厂能格式化地址并构造请求。
    @Test
    fun generatedFactoryFormatsUrlsAndBuildsRequests() {
        val request = RxHttp.get("https://example.test/users/%d", 7)
            .addQuery("page", 2)
            .addHeader("Accept", "application/json")
            .buildRequest()

        assertEquals("https://example.test/users/7?page=2", request.url.buildString())
        assertEquals("application/json", request.headers["Accept"])
    }

    // 检查 Kotlin 参数注解对应的工厂签名。
    @Test
    fun kotlinParameterAnnotationGeneratesFactory() {
        val request = RxHttp.getEncrypt("https://example.test/users")
            .buildRequest()

        assertEquals("https://example.test/users", request.url.buildString())
        assertEquals("GET", request.method.value)
    }
}
