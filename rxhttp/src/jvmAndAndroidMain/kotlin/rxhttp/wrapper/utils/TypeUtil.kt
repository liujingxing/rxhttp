package rxhttp.wrapper.utils

import rxhttp.wrapper.entity.OkResponse
import java.lang.reflect.ParameterizedType
import java.lang.reflect.Type

/**
 * - Author: liujingxing
 * - Date: 2026-12-11 18:04:21 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
object TypeUtil {
    // 从继承关系中提取实际泛型参数。
    @JvmStatic
    fun getActualTypeParameters(type: Class<*>): Array<Type> =
        (type.genericSuperclass as? ParameterizedType)?.actualTypeArguments
            ?: throw IllegalStateException("Missing type parameter.")

    @JvmStatic
    fun getActualType(type: Type): Type? = (type as? ParameterizedType)
        ?.takeIf { it.rawType == OkResponse::class.java }
        ?.actualTypeArguments?.firstOrNull()
}
