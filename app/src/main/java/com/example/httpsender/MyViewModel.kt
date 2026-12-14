package com.example.httpsender

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.httpsender.entity.Article
import com.example.httpsender.entity.PageList
import com.example.httpsender.shared.generated.toAwaitResponse
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import rxhttp.awaitResult
import rxhttp.retry
import rxhttp.timeout
import rxhttp.wrapper.param.RxHttp

/**
 * User: ljx
 * Date: 2019-05-31
 * Time: 21:50
 */
class MyViewModel(application: Application) : AndroidViewModel(application) {

    // 启动定时任务并管理其生命周期。
    fun startInterval() {
        viewModelScope.launch {
            var tick = 0L
            while (isActive) {
                delay(1_000)
                Log.e("LJX", "MyViewModel aLong=${tick++}")
            }
        }
    }

    // 演示失败后的请求重试。
    fun testRetry() = viewModelScope.launch {
        RxHttp.get("/article/list/0/json")
            .toAwaitResponse<PageList<Article>>()
            .timeout(100)
            .retry(2, 1000) {
                it is TimeoutCancellationException
            }
            .awaitResult {
                Log.e("LJX", "pageList=$it")
            }
            .onFailure {
                Log.e("LJX", "it=$it")
            }

    }
}
