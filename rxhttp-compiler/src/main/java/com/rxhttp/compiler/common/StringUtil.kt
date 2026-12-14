package com.rxhttp.compiler.common

import com.rxhttp.compiler.ksp.isVararg
import com.squareup.kotlinpoet.ParameterSpec
import com.squareup.kotlinpoet.TypeVariableName

/**
 * User: ljx
 * Date: 2022/8/10
 * Time: 11:28
 */
//返回参数名列表, 多个参数用逗号隔开, 如： a, b, c
fun List<ParameterSpec>.toParamNames(
    prefix: CharSequence = "",
    postfix: CharSequence = ""
): String = joinToString(", ", prefix, postfix) {
    // 可变参数转发时使用展开运算符。
    if (it.isVararg()) "*${it.name}" else it.name
}

//获取泛型字符串 比如:<T> 、<K, V>等等
fun List<TypeVariableName>.getTypeVariableString(): String {
    val types = joinToString { it.name }
    // 无类型变量时省略尖括号。
    return if (types.isEmpty()) "" else "<$types>"
}

//返回 javaTypeOf<T>, javaTypeOf<K>等
fun List<TypeVariableName>.getTypeOfString(): String =
    joinToString { "javaTypeOf<${it.name}>()" }


// 拼接元素并将索引传给转换函数。
fun <T> Iterable<T>.joinToStringIndexed(
    separator: CharSequence = ", ",
    prefix: CharSequence = "",
    postfix: CharSequence = "",
    limit: Int = -1,
    truncated: CharSequence = "...",
    transform: ((Int, T) -> CharSequence)
): String {
    var index = 0
    return joinToString(separator, prefix, postfix, limit, truncated) {
        transform.invoke(index++, it)
    }
}

// 先比较版本段的长度，再比较等长段的文本。
fun String.versionCompare(version: String): Int {
    val versionArr1 = split(".")
    val versionArr2 = version.split(".")
    val minLen = versionArr1.size.coerceAtMost(versionArr2.size)
    var diff = 0
    for (i in 0 until minLen) {
        val v1 = versionArr1[i]
        val v2 = versionArr2[i]
        diff = v1.length - v2.length
        // 段长度相同时按文本比较数值。
        if (diff == 0) {
            diff = v1.compareTo(v2)
        }
        // 首个不同的版本段决定顺序。
        if (diff != 0) {
            break
        }
    }
    // 首个不同的版本段决定顺序。
    return if (diff != 0) diff else versionArr1.size - versionArr2.size
}