package rxhttp.wrapper.coroutines

/**
 * User: ljx
 * Date: 2020/3/21
 * Time: 17:06
 */
interface Await<T> {

    // 挂起等待请求或上游结果。
    suspend fun await(): T
}

