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

val rxhttpKClass = com.squareup.kotlinpoet.ClassName(rxHttpPackage, RxHttp)

val K_TYPE = com.squareup.kotlinpoet.ClassName("java.lang.reflect", "Type")
val K_ARRAY_TYPE = ARRAY.parameterizedBy(K_TYPE)
