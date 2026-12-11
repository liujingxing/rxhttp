package com.rxhttp.compiler.common

import com.rxhttp.compiler.commonSources
import com.rxhttp.compiler.K_ARRAY_TYPE
import com.rxhttp.compiler.K_TYPE
import com.rxhttp.compiler.ksp.isVararg
import com.rxhttp.compiler.rxHttpPackage
import com.squareup.kotlinpoet.FileSpec
import com.squareup.kotlinpoet.FunSpec
import com.squareup.kotlinpoet.ParameterSpec
import com.squareup.kotlinpoet.TypeVariableName
import java.util.Locale

/**
 * User: ljx
 * Date: 2023/6/23
 * Time: 20:23
 */

fun getRxHttpExtensionFileSpec(
    toAwaitXxxFunList: List<FunSpec>,
    toFlowXxxFunList: List<FunSpec>,
): FileSpec {
    val fileSpecBuilder = FileSpec.builder(rxHttpPackage, "RxHttpExtension")
        .apply {
            if (commonSources) addImport("kotlin.reflect", "typeOf")
            else addImport("rxhttp.wrapper.utils", "javaTypeOf")
        }

    toAwaitXxxFunList.forEach { fileSpecBuilder.addFunction(it) }
    toFlowXxxFunList.forEach { fileSpecBuilder.addFunction(it) }
    return fileSpecBuilder.build()
}


fun List<ParameterSpec>.flapTypeParameterSpecTypes(
    typeVariableNames: List<TypeVariableName>
): List<ParameterSpec> {
    val parameterSpecs = mutableListOf<ParameterSpec>()
    forEachIndexed { index, parameterSpec ->
        if (index == 0 && typeVariableNames.isNotEmpty() &&
            (parameterSpec.isArrayType() || parameterSpec.isVarargType())
        ) {
            typeVariableNames.mapTo(parameterSpecs) {
                val variableName = "${it.name.lowercase(Locale.getDefault())}Type"
                ParameterSpec.builder(variableName, K_TYPE).build()
            }
        } else {
            parameterSpecs.add(parameterSpec)
        }
    }
    return parameterSpecs
}

fun ParameterSpec.isArrayType() = type == K_ARRAY_TYPE
fun ParameterSpec.isVarargType() = isVararg() && type == K_TYPE
