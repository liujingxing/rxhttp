@file:OptIn(ExperimentalStdlibApi::class)

package rxhttp.wrapper.utils

import com.google.gson.GsonBuilder
import rxhttp.wrapper.entity.ParameterizedTypeImpl
import java.lang.reflect.Type
import kotlin.reflect.KClass
import kotlin.reflect.javaType
import kotlin.reflect.typeOf

actual fun formatUrl(url: String, vararg args: Any?): String =
    if (args.isEmpty()) url else String.format(url, *args)

inline fun <reified T> javaTypeOf(): Type = typeOf<T>().javaType
fun Type.parameterizedBy(vararg types: Type): Type = ParameterizedTypeImpl.getParameterized(this, *types)
fun KClass<*>.parameterizedBy(vararg types: Type): Type = java.parameterizedBy(*types)

object GsonUtil {
    private val gson = buildGson()
    @JvmStatic fun buildGson() = GsonBuilder().serializeNulls().disableHtmlEscaping().create()
    @JvmStatic fun toJson(value: Any?): String = gson.toJson(value)
    @JvmStatic fun <T> fromJson(text: String, type: Type): T = gson.fromJson(text, type)
}

object Utils {
    @JvmStatic
    fun getWrapType(type: Type): Type = when {
        type == Void.TYPE -> Void::class.java
        type is Class<*> && type.isPrimitive -> type.kotlin.javaObjectType
        else -> type
    }
}
