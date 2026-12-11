@file:JvmName("ConverterKt")

package rxhttp.wrapper.utils

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import okhttp3.Response
import okhttp3.ResponseBody
import rxhttp.Platform
import rxhttp.wrapper.OkHttpCompat
import rxhttp.wrapper.callback.IConverter
import rxhttp.wrapper.entity.ParameterizedTypeImpl
import java.io.IOException
import java.lang.reflect.Type
import kotlin.reflect.KClass

/**
 * User: ljx
 * Date: 2020/8/15
 * Time: 11:48
 */
// 将响应转换为目标类型。
@Throws(IOException::class)
fun <T> Response.convertTo(rawType: KClass<*>, vararg types: Type): T =
    convertTo(rawType.java, *types)

// 将响应转换为目标类型。
@Throws(IOException::class)
fun <T> Response.convertTo(rawType: Type, vararg types: Type): T =
    Converter.convertTo(this, rawType, *types)

// 使用运行时泛型信息解析响应。
@Throws(IOException::class)
fun <T> Response.convertToParameterized(rawType: KClass<*>, vararg actualTypes: Type): T =
    convertToParameterized(rawType.java, *actualTypes)

// 使用运行时泛型信息解析响应。
@Throws(IOException::class)
fun <T> Response.convertToParameterized(rawType: Type, vararg actualTypes: Type): T =
    Converter.convertToParameterized(this, rawType, *actualTypes)

// 按目标类型进行转换。
@Throws(IOException::class)
fun <T> Response.convert(type: Type): T = Converter.convert(this, type)

open class Converter {
    companion object {
        @JvmStatic
        @Throws(IOException::class)
        fun <T> convertTo(response: Response, rawType: Type, vararg types: Type): T =
            convert(response, ParameterizedTypeImpl.get(rawType, *types))

        @JvmStatic
        @Throws(IOException::class)
        fun <T> convertToParameterized(response: Response, rawType: Type, vararg actualTypes: Type): T =
            convert(response, ParameterizedTypeImpl.getParameterized(rawType, *actualTypes))

        @JvmStatic
        @Suppress("UNCHECKED_CAST")
        @Throws(IOException::class)
        fun <T> convert(response: Response, type: Type): T {
            val body = OkHttpCompat.throwIfFail(response)
            if (type === ResponseBody::class.java) {
                try {
                    return OkHttpCompat.buffer(body) as T
                } finally {
                    body.close()
                }
            }
            if (Platform.get().isAndroid() && type === Bitmap::class.java) {
                return BitmapFactory.decodeStream(body.byteStream()) as T
            }
            val decode = OkHttpCompat.needDecodeResult(response)
            val converter = OkHttpCompat.request(response).tag(IConverter::class.java)
            return converter!!.convert<T>(body, type, decode)
        }
    }
}
