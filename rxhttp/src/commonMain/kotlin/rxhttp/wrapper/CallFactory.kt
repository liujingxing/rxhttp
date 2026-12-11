package rxhttp.wrapper

import rxhttp.wrapper.http.RxHttpCall
import rxhttp.wrapper.param.AbstractBodyParam
import kotlin.reflect.KClass

fun interface CallFactory {
    fun newCall(): RxHttpCall
}

interface ITag {
    fun <T : Any> tag(type: KClass<T>, tag: T?): CallFactory
}

interface BodyParamFactory : CallFactory {
    val param: AbstractBodyParam<*>
}
