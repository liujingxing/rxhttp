package rxhttp.wrapper.utils

import rxhttp.wrapper.entity.OkResponse
import java.lang.reflect.ParameterizedType
import java.lang.reflect.Type

open class TypeUtil {
    companion object {
        @JvmStatic
        fun getActualTypeParameters(clazz: Class<*>): Array<Type> {
            val superclass = clazz.genericSuperclass
            if (superclass is ParameterizedType) return superclass.actualTypeArguments
            throw RuntimeException("Missing type parameter.")
        }

        @JvmStatic
        fun getActualType(type: Type?): Type? {
            if (type is ParameterizedType && type.rawType === OkResponse::class.java) {
                return type.actualTypeArguments[0]
            }
            return null
        }
    }
}
