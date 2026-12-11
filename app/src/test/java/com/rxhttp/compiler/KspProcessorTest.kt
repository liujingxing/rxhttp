package com.rxhttp.compiler

import org.junit.Assert.assertEquals
import org.junit.Test
import rxhttp.wrapper.param.RxHttp

class KspProcessorTest {

    @Test
    fun generatedFactoryFormatsUrlsAndBuildsRequests() {
        val request = RxHttp.get("https://example.test/users/%d", 7)
            .addQuery("page", 2)
            .addHeader("Accept", "application/json")
            .buildRequest()

        assertEquals("https://example.test/users/7?page=2", request.url.buildString())
        assertEquals("application/json", request.headers["Accept"])
    }

    @Test
    fun javaParameterAnnotationGeneratesKotlinFactory() {
        val request = RxHttp.getEncrypt("https://example.test/users")
            .buildRequest()

        assertEquals("https://example.test/users", request.url.buildString())
        assertEquals("GET", request.method.value)
    }
}
