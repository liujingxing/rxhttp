package com.example.httpsender

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import rxhttp.wrapper.param.RxHttp
import java.util.concurrent.TimeUnit.SECONDS

/**
 * - Author: liujingxing
 * - Date: 2026-12-14 16:35:35 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
@RunWith(AndroidJUnit4::class)
class ExampleInstrumentedTest {
    // 在设备上核对示例应用包名，并限制真实网络请求的最长等待时间。
    @Test
    fun useAppContext() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals(BuildConfig.APPLICATION_ID, context.packageName)
        RxHttp.get("https://www.wanandroid.com/article/list/0/json")
            .toObservableString()
            .test()
            .awaitDone(30, SECONDS)
            .assertComplete()
            .assertNoErrors()
            .assertValueCount(1)
    }
}
