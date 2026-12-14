package com.rxhttp.compiler.ksp

import com.rxhttp.compiler.commonSources

import com.google.devtools.ksp.KspExperimental
import com.google.devtools.ksp.processing.CodeGenerator
import com.google.devtools.ksp.processing.KSPLogger
import com.google.devtools.ksp.symbol.KSClassDeclaration
import com.google.devtools.ksp.symbol.KSFile
import com.google.devtools.ksp.symbol.KSPropertyDeclaration
import com.rxhttp.compiler.common.toParamNames
import com.rxhttp.compiler.rxHttpPackage
import com.rxhttp.compiler.rxhttpKClass
import com.squareup.kotlinpoet.ANY
import com.squareup.kotlinpoet.CodeBlock
import com.squareup.kotlinpoet.FileSpec
import com.squareup.kotlinpoet.FunSpec
import com.squareup.kotlinpoet.KModifier
import com.squareup.kotlinpoet.ParameterizedTypeName.Companion.parameterizedBy
import com.squareup.kotlinpoet.STRING
import com.squareup.kotlinpoet.TypeSpec
import com.squareup.kotlinpoet.TypeVariableName
import com.squareup.kotlinpoet.jvm.jvmStatic
import com.squareup.kotlinpoet.ksp.toTypeParameterResolver
import com.squareup.kotlinpoet.ksp.toTypeVariableName
import com.squareup.kotlinpoet.ksp.writeTo
import rxhttp.wrapper.annotation.Domain
import rxhttp.wrapper.annotation.KtorClient
import rxhttp.wrapper.annotation.Param

/**
 * User: ljx
 * Date: 2020/5/30
 * Time: 19:03
 */
class RxHttpWrapper(private val logger: KSPLogger) {

    private val classMap = LinkedHashMap<String, Wrapper>()

    private val elementMap = LinkedHashMap<String, KSClassDeclaration>()
    private val ksFiles = mutableSetOf<KSFile>()

    // 校验并收集RxHttpWrapper声明供后续生成。
    @KspExperimental
    fun add(ksClassDeclaration: KSClassDeclaration) {
        val annotation =
            // 跳过未标记的参数声明。
            ksClassDeclaration.annotation(Param::class.java.name) ?: return
        val name: String = annotation.stringArgument("methodName")
        elementMap[name] = ksClassDeclaration
        ksFiles.add(ksClassDeclaration.containingFile!!)
    }

    // 将客户端绑定到包装类。
    @KspExperimental
    fun addKtorClient(property: KSPropertyDeclaration) {
        // 仅处理声明了客户端注解的属性。
        val okClient = property.annotation(KtorClient::class.java.name) ?: return
        val className = okClient.stringArgument("className")
        // 未指定类名时无需生成独立包装类。
        if (className.isEmpty()) return
        var wrapper = classMap[className]
        // 首次遇到包装类时初始化配置。
        if (wrapper == null) {
            wrapper = Wrapper()
            classMap[className] = wrapper
        }
        // 禁止重复绑定客户端。
        if (wrapper.okClientName != null) {
            val msg = "@KtorClient annotation className cannot be the same"
            logger.error(msg, property)
        }
        var name = okClient.stringArgument("name")
        // 注解未指定名称时从声明名推导生成入口。
        if (name.isBlank()) {
            name = property.simpleName.asString().firstLetterUpperCase()
        }
        wrapper.okClientName = name
        ksFiles.add(property.containingFile!!)
    }

    // 将域名绑定到包装类。
    @KspExperimental
    fun addDomain(property: KSPropertyDeclaration) {
        // 仅处理声明域名的属性。
        val domain = property.annotation(Domain::class.java.name) ?: return
        val className = domain.stringArgument("className")
        // 未指定包装类时跳过分组。
        if (className.isEmpty()) return
        var wrapper = classMap[className]
        // 首次遇到包装类时初始化配置。
        if (wrapper == null) {
            wrapper = Wrapper()
            classMap[className] = wrapper
        }
        // 禁止重复绑定域名。
        if (wrapper.domainName != null) {
            val msg = "@Domain annotation className cannot be the same"
            logger.error(msg, property)
        }
        var name = domain.stringArgument("name")
        // 注解未指定名称时从声明名推导生成入口。
        if (name.isBlank()) {
            name = property.simpleName.asString().firstLetterUpperCase()
        }
        wrapper.domainName = name
        ksFiles.add(property.containingFile!!)
    }

    // 合并客户端和域名生成包装入口。
    @KspExperimental
    fun generateRxWrapper(codeGenerator: CodeGenerator) {
        val requestFunList = generateRequestFunList()

        //生成多个RxHttp的包装类
        classMap.forEach { (className, wrapper) ->
            val funBody = CodeBlock.builder()
            wrapper.okClientName?.let {
                funBody.addStatement("set$it()")
            }
            wrapper.domainName?.let {
                funBody.addStatement("setDomainTo${it}IfAbsent()")
            }
            val wildcard = TypeVariableName("*")
            val rxHttpName = rxhttpKClass.parameterizedBy(wildcard, wildcard)
            val typeVariable = TypeVariableName("R", rxHttpName)
            val funList = ArrayList<FunSpec>()
            FunSpec.builder("wrapper")
                .addKdoc("本类所有方法都会调用本方法")
                .addModifiers(KModifier.PRIVATE)
                .receiver(typeVariable)
                .addTypeVariable(typeVariable)
                .addCode(funBody.build())
                .addCode("return this")
                .returns(typeVariable)
                .build()
                .apply { funList.add(this) }
            funList.addAll(requestFunList)

            val rxHttpBuilder = TypeSpec.objectBuilder("Rx${className}Http")
                .addKdoc(
                    """
                    本类由@Domain、@KtorClient注解中的className字段生成  类命名方式: Rx + {className字段值} + Http
                    Github
                    https://github.com/liujingxing/rxhttp
                    https://github.com/liujingxing/rxhttp/wiki/FAQ
                    https://github.com/liujingxing/rxhttp/wiki/更新日志
                """.trimIndent()
                )
                .addFunctions(funList)

            FileSpec.builder(rxHttpPackage, "Rx${className}Http")
                .addType(rxHttpBuilder.build())
                .build()
                .writeTo(codeGenerator, false, ksFiles)
        }
    }


    // 为请求类型生成工厂方法列表。
    @KspExperimental
    private fun generateRequestFunList(): ArrayList<FunSpec> {
        val funList = ArrayList<FunSpec>() //方法集合
        val funMap = LinkedHashMap<String, String>()
        funMap["get"] = "RxHttpNoBodyParam"
        funMap["head"] = "RxHttpNoBodyParam"
        funMap["postBody"] = "RxHttpBodyParam"
        funMap["putBody"] = "RxHttpBodyParam"
        funMap["patchBody"] = "RxHttpBodyParam"
        funMap["deleteBody"] = "RxHttpBodyParam"
        funMap["postForm"] = "RxHttpFormParam"
        funMap["putForm"] = "RxHttpFormParam"
        funMap["patchForm"] = "RxHttpFormParam"
        funMap["deleteForm"] = "RxHttpFormParam"
        funMap["postJson"] = "RxHttpJsonParam"
        funMap["putJson"] = "RxHttpJsonParam"
        funMap["patchJson"] = "RxHttpJsonParam"
        funMap["deleteJson"] = "RxHttpJsonParam"
        funMap["postJsonArray"] = "RxHttpJsonArrayParam"
        funMap["putJsonArray"] = "RxHttpJsonArrayParam"
        funMap["patchJsonArray"] = "RxHttpJsonArrayParam"
        funMap["deleteJsonArray"] = "RxHttpJsonArrayParam"
        funMap.forEach { (key, value) ->
            val returnType = rxhttpKClass.peerClass(value)
            FunSpec.builder(key)
                // 只为 Java 调用生成静态方法。
                .apply { if (!commonSources) jvmStatic() }
                .addParameter("url", STRING)
                .addParameter("formatArgs", ANY, true, KModifier.VARARG)
                .addStatement("return RxHttp.${key}(url, *formatArgs).wrapper()")
                .returns(returnType)
                .build()
                .apply { funList.add(this) }
        }

        elementMap.forEach { (key, ksClass) ->
            val rxHttpTypeNames = ksClass.typeParameters.map {
                it.toTypeVariableName()
            }

            val rxHttpName = "RxHttp${ksClass.simpleName.asString()}"
            val rxHttpParamName = rxhttpKClass.peerClass(rxHttpName)
            // 有自定义包装类型时补充对应入口。
            val funReturnType = if (rxHttpTypeNames.isNotEmpty()) {
                rxHttpParamName.parameterizedBy(*rxHttpTypeNames.toTypedArray())
            } else {
                rxHttpParamName
            }

            val classTypeParams = ksClass.typeParameters.toTypeParameterResolver()
            //遍历public构造方法
            ksClass.getPublicConstructors().forEach { function ->
                val functionTypeParams = function.typeParameters
                    .toTypeParameterResolver(classTypeParams)
                //构造方法参数
                val parameterSpecs = function.parameters
                    .mapTo(ArrayList()) { it.toKParameterSpec(functionTypeParams) }
                // 首个字符串参数支持地址格式化。
                if (parameterSpecs.firstOrNull()?.type == STRING) {
                    parameterSpecs.add(newParameterSpec("formatArgs", ANY, true, KModifier.VARARG))
                }
                val prefix = "return RxHttp.$key("
                val postfix = ").wrapper()"
                val funBody = parameterSpecs.toParamNames(prefix, postfix)
                FunSpec.builder(key)
                    // 只为 Java 调用生成静态方法。
                    .apply { if (!commonSources) jvmStatic() }
                    .addParameters(parameterSpecs)
                    .addTypeVariables(rxHttpTypeNames)
                    .addStatement(funBody)
                    .returns(funReturnType)
                    .build()
                    .apply { funList.add(this) }
            }
        }
        return funList
    }

    class Wrapper {
        var domainName: String? = null
        var okClientName: String? = null
    }
}