package com.rxhttp.compiler.ksp

import com.google.devtools.ksp.KspExperimental
import com.google.devtools.ksp.getConstructors
import com.google.devtools.ksp.processing.CodeGenerator
import com.google.devtools.ksp.symbol.KSClassDeclaration
import com.google.devtools.ksp.symbol.KSFile
import com.rxhttp.compiler.common.getRxHttpExtensionFileSpec
import com.rxhttp.compiler.common.getTypeOfString
import com.rxhttp.compiler.common.getTypeVariableString
import com.rxhttp.compiler.common.isArrayType
import com.rxhttp.compiler.common.isVarargType
import com.rxhttp.compiler.common.toParamNames
import com.squareup.kotlinpoet.ClassName
import com.squareup.kotlinpoet.CodeBlock
import com.squareup.kotlinpoet.FunSpec
import com.squareup.kotlinpoet.KModifier
import com.squareup.kotlinpoet.MemberName
import com.squareup.kotlinpoet.ParameterSpec
import com.squareup.kotlinpoet.ParameterizedTypeName.Companion.parameterizedBy
import com.squareup.kotlinpoet.ksp.addOriginatingKSFile
import com.squareup.kotlinpoet.ksp.originatingKSFiles
import com.squareup.kotlinpoet.ksp.toClassName
import com.squareup.kotlinpoet.ksp.toTypeParameterResolver
import com.squareup.kotlinpoet.ksp.toTypeVariableName
import com.squareup.kotlinpoet.ksp.writeTo

/**
 * User: ljx
 * Date: 2020/3/9
 * Time: 17:04
 */
class RxHttpExtensions {

    private val requestFactoryName = ClassName("rxhttp.wrapper", "RequestFactory")
    private val awaitName = ClassName("rxhttp.wrapper.coroutines", "RequestAwait")

    private val toFlowXxxFunList = ArrayList<FunSpec>()
    private val toAwaitXxxFunList = ArrayList<FunSpec>()

    //根据@Parser注解，生成 toAwaitXxx() 和 toFlowXxx() 方法
    @KspExperimental
    fun generateRxHttpExtendFun(ksClass: KSClassDeclaration, key: String, hasFactory: Boolean) {

        //遍历获取泛型类型
        val typeVariableNames = ksClass.typeParameters.map {
            it.toTypeVariableName().copy(reified = true)
        }
        // 无法推断结果类型时停止生成扩展。
        val onParserFunReturnType = ksClass.getParserTypeParam() ?: return

        val typeCount = typeVariableNames.size  //泛型数量
        val customParser = ksClass.toClassName()
        val types = typeVariableNames.getTypeVariableString()

        // 工厂和构造方法共用相同的 Await、Flow 方法签名。
        fun addExtensions(parser: CodeBlock, parameterList: List<ParameterSpec>) {
            val modifiers = ArrayList<KModifier>()
            // 按声明传递泛型变量。
            if (typeVariableNames.isNotEmpty()) {
                modifiers.add(KModifier.INLINE)
            }

            val toAwait = MemberName("rxhttp", "toAwait")
            FunSpec.builder("toAwait$key")
                .addOriginatingKSFile(ksClass.containingFile!!)
                .addModifiers(modifiers)
                .receiver(requestFactoryName)
                .addParameters(parameterList)
                .addTypeVariables(typeVariableNames)
                .addCode("return %M(%L)", toAwait, parser)
                .returns(awaitName.parameterizedBy(onParserFunReturnType))
                .build()
                .apply { toAwaitXxxFunList.add(this) }

            val requestFlow = ClassName("rxhttp.wrapper.coroutines", "RequestFlow")
            val toFlow = MemberName("rxhttp", "toFlow")
            FunSpec.builder("toFlow$key")
                .addOriginatingKSFile(ksClass.containingFile!!)
                .addModifiers(modifiers)
                .receiver(requestFactoryName)
                .addParameters(parameterList)
                .addTypeVariables(typeVariableNames)
                .addCode("return %M(%L)", toFlow, parser)
                .returns(requestFlow.parameterizedBy(onParserFunReturnType))
                .build()
                .apply { toFlowXxxFunList.add(this) }
        }

        // 零业务参数的入口优先交给解析器的伴生工厂。
        if (hasFactory) {
            addExtensions(CodeBlock.of("%T.create%L()", customParser, types), emptyList())
        }
        //遍历构造方法
        for (constructor in ksClass.getConstructors()) {
            // 跳过无法接收泛型信息的构造函数。
            if (!constructor.isValid(typeCount)) continue
            val classTypeParams = ksClass.typeParameters.toTypeParameterResolver()
            val functionTypeParams =
                constructor.typeParameters.toTypeParameterResolver(classTypeParams)
            val originParameterSpecs = constructor.parameters.map {
                it.toKParameterSpec(functionTypeParams)
            }
            val typeParameter = originParameterSpecs.firstOrNull()?.takeIf {
                typeCount > 0 && (it.isArrayType() || it.isVarargType())
            }
            // 剔除由生成器补入的类型参数。
            val parameterList = originParameterSpecs.drop(if (typeParameter == null) typeCount else 1)

            // 仅跳过与工厂重复的签名，保留带额外参数的构造方法。
            if (hasFactory && parameterList.isEmpty()) continue
            val typeOfs = typeVariableNames.getTypeOfString()
            // 数组形式的类型令牌需要合并传入。
            val typeArguments = if (typeParameter?.isArrayType() == true && !typeParameter.isVararg()) {
                "arrayOf($typeOfs)"
            } else typeOfs
            // 按可变参数签名展开剩余实参。
            val otherArguments = if (typeParameter?.isVararg() == true) {
                parameterList.joinToString { CodeBlock.of("%N = %N", it, it).toString() }
            } else parameterList.toParamNames()
            val arguments = listOf(typeArguments, otherArguments)
                .filter { it.isNotEmpty() }
                .joinToString()
            addExtensions(CodeBlock.of("%T%L(%L)", customParser, types, arguments), parameterList)

        }
    }


    // 将生成的类输出到目标文件。
    fun generateClassFile(codeGenerator: CodeGenerator, defaultKsFile: KSFile?) {
        val fileSpec =
            getRxHttpExtensionFileSpec(toAwaitXxxFunList, toFlowXxxFunList)
        val originatingKSFiles = fileSpec.originatingKSFiles().toMutableList()
        // 没有关联源文件时尝试补入默认源文件。
        if (originatingKSFiles.isEmpty()) {
            defaultKsFile?.let { originatingKSFiles.add(it) }
        }
        fileSpec.writeTo(codeGenerator, true, originatingKSFiles)
    }
}
