package rxhttp.wrapper.utils

import rxhttp.wrapper.entity.OkResponse
import java.lang.reflect.ParameterizedType
import java.lang.reflect.Type

object TypeUtil {
    @JvmStatic
    fun getActualTypeParameters(type: Class<*>): Array<Type> =
        (type.genericSuperclass as? ParameterizedType)?.actualTypeArguments
            ?: throw IllegalStateException("Missing type parameter.")

    @JvmStatic
    fun getActualType(type: Type): Type? = (type as? ParameterizedType)
        ?.takeIf { it.rawType == OkResponse::class.java }
        ?.actualTypeArguments?.firstOrNull()
}
