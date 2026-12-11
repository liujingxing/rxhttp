package rxhttp.wrapper

import okhttp3.Call
import rxhttp.wrapper.param.AbstractBodyParam

/**
 * User: ljx
 * Date: 2020/3/21
 * Time: 23:56
 */
interface CallFactory {

    // 为当前请求创建独立调用。
    fun newCall(): Call
}

interface ITag {

    // 设置或读取请求关联的标签。
    fun <T> tag(type: Class<in T>, tag: T): CallFactory
}

interface BodyParamFactory : CallFactory {
    val param: AbstractBodyParam<*>
}



