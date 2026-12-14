package com.rxhttp.compiler

import com.squareup.kotlinpoet.ARRAY
import com.squareup.kotlinpoet.ParameterizedTypeName.Companion.parameterizedBy

/**
 * User: ljx
 * Date: 2021/11/23
 * Time: 16:10
 */

const val RxHttp = "RxHttp"

const val defaultPackageName = "rxhttp.wrapper.param"
const val rxhttp_package = "rxhttp_package"
const val rxhttp_debug = "rxhttp_debug"
const val rxhttp_android_platform = "rxhttp_android_platform"

const val rxhttp_platform = "rxhttp_platform"

val rxhttpKClass get() = com.squareup.kotlinpoet.ClassName(rxHttpPackage, RxHttp)

// 各平台的泛型解析器统一接收 Kotlin 类型。
val K_TYPE = com.squareup.kotlinpoet.ClassName("kotlin.reflect", "KType")
val K_ARRAY_TYPE get() = ARRAY.parameterizedBy(K_TYPE)
