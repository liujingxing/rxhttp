package com.example.httpsender

import android.util.Log
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import com.example.httpsender.entity.Article
import com.example.httpsender.entity.PageList
import com.example.httpsender.shared.generated.toAwaitResponse
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import rxhttp.awaitResult
import rxhttp.delay
import rxhttp.onErrorReturnItem
import rxhttp.retry
import rxhttp.startDelay
import rxhttp.timeout
import rxhttp.wrapper.cache.CacheMode
import rxhttp.wrapper.param.RxHttp

/**
 * User: ljx
 * Date: 2019-05-26
 * Time: 15:20
 */
class Presenter(owner: LifecycleOwner) {
    private val scope = owner.lifecycleScope

    // 演示响应式调用。
    fun test() {
        scope.launch {
            var tick = 0L
            while (isActive) {
                delay(1_000)
                Log.e("LJX", "accept aLong=${tick++}")
            }
        }
    }

    // 演示失败后的请求重试。
    fun testRetry() {
        scope.launch {
            RxHttp.postForm("/article/query/0/json")
                .add("k", "性能优化")
                .setCacheMode(CacheMode.ONLY_NETWORK)
                .toAwaitResponse<PageList<Article>>()
                .delay(100)
                .startDelay(100)
                .onErrorReturnItem(PageList())
                .timeout(1000)
                .retry(2, 1000) {
                    it is TimeoutCancellationException
                }
                .awaitResult {
                    Log.e("RxHttp", "onNext = $it")
                }.onFailure {
                    Log.e("RxHttp", "onError = $it")
                }
        }
    }
}
