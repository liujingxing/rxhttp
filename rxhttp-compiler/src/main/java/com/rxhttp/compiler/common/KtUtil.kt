package com.rxhttp.compiler.common

import com.rxhttp.compiler.K_ARRAY_TYPE
import com.rxhttp.compiler.K_TYPE
import com.rxhttp.compiler.ksp.isVararg
import com.rxhttp.compiler.rxHttpPackage
import com.squareup.kotlinpoet.FileSpec
import com.squareup.kotlinpoet.FunSpec
import com.squareup.kotlinpoet.ParameterSpec

/**
 * User: ljx
 * Date: 2023/6/23
 * Time: 20:23
 */

// 创建RxHttp扩展文件的生成模型。
fun getRxHttpExtensionFileSpec(
    toAwaitXxxFunList: List<FunSpec>,
    toFlowXxxFunList: List<FunSpec>,
): FileSpec {
    val fileSpecBuilder = FileSpec.builder(rxHttpPackage, "RxHttpExtension")
        .addImport("kotlin.reflect", "typeOf")

    toAwaitXxxFunList.forEach { fileSpecBuilder.addFunction(it) }
    toFlowXxxFunList.forEach { fileSpecBuilder.addFunction(it) }
    return fileSpecBuilder.build()
}


// 判断生成的参数是否需要按数组传递。
fun ParameterSpec.isArrayType() = type == K_ARRAY_TYPE
// 判断参数是否接收可变实参。
fun ParameterSpec.isVarargType() = isVararg() && type == K_TYPE
