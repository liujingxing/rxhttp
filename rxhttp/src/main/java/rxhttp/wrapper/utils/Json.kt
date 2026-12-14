@file:JvmName("JsonUtil")

package rxhttp.wrapper.utils

import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonPrimitive
import com.google.gson.internal.LazilyParsedNumber
import java.util.*

/**
 * User: ljx
 * Date: 2020/8/1
 * Time: 17:27
 */

// 还原JSON节点对应的运行时值。
fun JsonElement.toAny(): Any? {
    // 按节点类型递归还原对象、数组和标量。
    return when (this) {
        is JsonObject -> toMap()
        is JsonArray -> toList()
        is JsonPrimitive -> toAny()
        else -> null
    }
}

// 将JSON对象递归转换为映射。
fun JsonObject.toMap(): Map<String, Any?> {
    val map: MutableMap<String, Any?> = LinkedHashMap()
    for ((key, value) in entrySet()) {
        map[key] = value.toAny()
    }
    return map
}

// 将JSON数组递归转换为列表。
fun JsonArray.toList(): List<Any?> = map { it.toAny() }

// 还原JSON节点对应的运行时值。
fun JsonPrimitive.toAny(): Any {
    // 保留数字与布尔类型，其余按字符串读取。
    return when {
        isNumber -> asNumber.toNumber()
        isBoolean -> asBoolean
        else -> asString
    }
}

/**
 * 因fastJson、moshi等第三方数据解析工具正常情况下无法对LazilyParsedNumber类型数据，做出正确的序列化操作
 * 故对于正常数据，转为基本类型，对于超大整型、浮点型数据，转为BigInteger、BigDecimal (moshi 需要额外配置，才能对这两个数据类型正常序列化)
 */
fun Number.toNumber(): Number {
    // 延迟解析的数字按原始文本恢复。
    return if (this is LazilyParsedNumber) {
        val number = toString()
        // 含小数点时优先尝试浮点表示。
        if (number.contains(".")) {
            val double = toDouble()
            // 仅接受可无损往返的浮点数。
            if (double.toString() == number) {
                double
            } else {
                number.toBigDecimal()
            }
        } else {
            val long = toLong()
            // 仅接受可无损往返的整数。
            if (long.toString() == number) {
                long
            } else {
                number.toBigInteger()
            }
        }
    } else this
}