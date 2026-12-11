package com.rxhttp.compiler

import com.squareup.javapoet.ClassName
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
const val rxhttp_incremental = "rxhttp_incremental"
const val rxhttp_debug = "rxhttp_debug"
const val rxhttp_android_platform = "rxhttp_android_platform"

const val rxhttp_platform = "rxhttp_platform"

val rxhttpKClass get() = com.squareup.kotlinpoet.ClassName(rxHttpPackage, RxHttp)
val rxhttpClass: ClassName get() = ClassName.get(rxHttpPackage, RxHttp)

val K_TYPE get() = if (commonSources) com.squareup.kotlinpoet.ClassName("kotlin.reflect", "KType")
    else com.squareup.kotlinpoet.ClassName("java.lang.reflect", "Type")
val K_ARRAY_TYPE get() = ARRAY.parameterizedBy(K_TYPE)
