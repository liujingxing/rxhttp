package com.rxhttp.compiler.ksp

import com.google.devtools.ksp.KspExperimental
import com.google.devtools.ksp.getAnnotationsByType
import com.google.devtools.ksp.getConstructors
import com.google.devtools.ksp.isAbstract
import com.google.devtools.ksp.isPublic
import com.google.devtools.ksp.processing.CodeGenerator
import com.google.devtools.ksp.processing.KSPLogger
import com.google.devtools.ksp.processing.Resolver
import com.google.devtools.ksp.symbol.KSClassDeclaration
import com.google.devtools.ksp.symbol.KSFile
import com.google.devtools.ksp.symbol.KSVisitorVoid
import com.rxhttp.compiler.K_TYPE
import com.rxhttp.compiler.common.flapTypeParameterSpecTypes
import com.rxhttp.compiler.common.isArrayType
import com.rxhttp.compiler.common.toParamNames
import com.squareup.kotlinpoet.AnnotationSpec
import com.squareup.kotlinpoet.ClassName
import com.squareup.kotlinpoet.FunSpec
import com.squareup.kotlinpoet.ParameterSpec
import com.squareup.kotlinpoet.ParameterizedTypeName
import com.squareup.kotlinpoet.ParameterizedTypeName.Companion.parameterizedBy
import com.squareup.kotlinpoet.TypeVariableName
import com.squareup.kotlinpoet.ksp.addOriginatingKSFile
import com.squareup.kotlinpoet.ksp.toClassName
import com.squareup.kotlinpoet.ksp.toTypeParameterResolver
import com.squareup.kotlinpoet.ksp.toTypeVariableName
import rxhttp.wrapper.annotation.Parser
import java.util.*

/**
 * User: ljx
 * Date: 2021/10/17
 * Time: 22:33
 */
class ParserVisitor(
    private val resolver: Resolver,
    private val logger: KSPLogger
) : KSVisitorVoid(enableNewFeatures = true) {

    private val ksClassMap = LinkedHashMap<String, KSClassDeclaration>()

    val originatingKSFiles: List<KSFile>
        get() = ksClassMap.values.map { it.containingFile!! }

    // 收集自定义类并生成对应调用入口。
    @KspExperimental
    override fun visitClassDeclaration(classDeclaration: KSClassDeclaration, data: Unit) {
        try {
            classDeclaration.checkParserValidClass(resolver)
            val annotation = classDeclaration.getAnnotationsByType(Parser::class).firstOrNull()
            var name = annotation?.name
            // 注解未指定名称时从声明名推导生成入口。
            if (name.isNullOrBlank()) {
                name = classDeclaration.simpleName.toString()
            }
            ksClassMap[name] = classDeclaration
        } catch (e: NoSuchElementException) {
            logger.error(e, classDeclaration)
        }
    }

    // 生成可公开调用的函数列表。
    @KspExperimental
    fun generateExtensions(
        codeGenerator: CodeGenerator,
        companionFunList: MutableList<FunSpec>,
        defaultKsFile: KSFile?
    ) {
        val rxHttpExtensions = RxHttpExtensions(logger)
        //遍历自定义解析器
        ksClassMap.forEach { (parserAlias, ksClass) ->
            //生成kotlin编写的toAwaitXxx/toFlowXxx方法
            rxHttpExtensions.generateRxHttpExtendFun(ksClass, parserAlias)
            ksClass.wrapperMethods(companionFunList)
        }
        rxHttpExtensions.generateClassFile(codeGenerator, defaultKsFile)
    }
}

@KspExperimental
private fun KSClassDeclaration.wrapperMethods(
    companionFunList: MutableList<FunSpec>,
) {
    //onParser方法返回类型
    val onParserFunReturnType = getParserTypeParam() ?: return
    val typeVariableNames = typeParameters.map { it.toTypeVariableName() }
    val typeCount = typeVariableNames.size  //泛型数量
    val customParser = toClassName()

    //遍历构造方法
    for (constructor in getConstructors()) {
        // 跳过无法接收泛型信息的构造函数。
        if (!constructor.isValid(typeCount)) continue
        val classTypeParams = typeParameters.toTypeParameterResolver()
        val functionTypeParams =
            constructor.typeParameters.toTypeParameterResolver(classTypeParams)
        //原始参数
        val originParameterSpecs = constructor.parameters.map {
            it.toKParameterSpec(functionTypeParams)
        }
        //将原始参数里的第一个Type数组或Type类型可变参数转换为n个Type类型参数，n为泛型数量
        val typeParameterSpecs = originParameterSpecs.flapTypeParameterSpecTypes(typeVariableNames)
        // 单类型变量可直接作为解析结果。
        if (typeCount == 1 && onParserFunReturnType is TypeVariableName) {
            val t = TypeVariableName("T")
            val typeUtil = ClassName("rxhttp.wrapper.utils", "TypeUtil")
            val okResponseParser = ClassName("rxhttp.wrapper.parse", "OkResponseParser")
            val parserClass = okResponseParser.peerClass("Parser").parameterizedBy(t)

            val suppressAnnotation = AnnotationSpec.builder(Suppress::class)
                .addMember("%S", "UNCHECKED_CAST")
                .build()

            val firstParamName = typeParameterSpecs.first().name
            val paramNames = typeParameterSpecs.toParamNames(originParameterSpecs, typeCount)
                .replace(firstParamName, "actualType")

            FunSpec.builder("wrap${customParser.simpleName}")
                .addOriginatingKSFile(containingFile!!)
                .addAnnotation(suppressAnnotation)
                .addTypeVariable(t)
                .addParameters(typeParameterSpecs)
                .returns(parserClass)
                .addCode(
                    """
                    val actualType = %T.getActualType($firstParamName) ?: $firstParamName
                    val parser = %T<Any>($paramNames)
                    val actualParser = if (actualType == $firstParamName) parser else %T(parser)
                    return actualParser as Parser<T>
                """.trimIndent(), typeUtil, customParser, okResponseParser
                )
                .build()
                .apply { companionFunList.add(this) }
        }
    }
}

// 拼接调用参数并保留展开运算符。
private fun List<ParameterSpec>.toParamNames(
    originParamsSpecs: List<ParameterSpec>,
    typeCount: Int
): String {
    val isArrayType = typeCount > 0 && originParamsSpecs.first().isArrayType()
    val paramNames = StringBuilder()
    // 用数组承载多个运行时类型。
    if (isArrayType) {
        paramNames.append("arrayOf(")
    }
    forEachIndexed { index, parameterSpec ->
        // 后续参数之间插入分隔符。
        if (index > 0) paramNames.append(", ")
        // 转发可变参数时展开数组。
        if (parameterSpec.isVararg()) paramNames.append("*")
        paramNames.append(parameterSpec.name)
        // 在最后一个类型参数后结束数组。
        if (isArrayType && index == typeCount - 1) {
            paramNames.append(")")
        }
    }
    return paramNames.toString()
}
// 校验解析器声明及其泛型约束。
@Throws(NoSuchElementException::class)
private fun KSClassDeclaration.checkParserValidClass(resolver: Resolver) {
    val elementQualifiedName = qualifiedName?.asString()
    // 生成代码不能访问非公开声明。
    if (!isPublic()) {
        throw NoSuchElementException("The class '$elementQualifiedName' must be public")
    }
    // 抽象声明不能实例化。
    if (isAbstract()) {
        val msg =
            "The class '$elementQualifiedName' is abstract. You can't annotate abstract classes with @${Parser::class.java.simpleName}"
        throw NoSuchElementException(msg)
    }

    val className = "rxhttp.wrapper.parse.Parser"
    // 校验泛型擦除后的继承关系。
    if (!asStarProjectedType().instanceOf(className, resolver)) {
        val msg =
            "The class '$elementQualifiedName' annotated with @${Parser::class.java.simpleName} must inherit from $className"
        throw NoSuchElementException(msg)
    }

    val typeParameterList = typeParameters
    val typeCount = typeParameterList.size
    // 有泛型时才需要运行时类型。
    if (typeCount > 0) {
        //查找带 java.lang.reflect.Type 参数的构造方法
        val isValid = getConstructors().any { it.isValid(typeCount) }
        // 没有匹配的构造方法时生成可供修正的签名提示。
        if (!isValid) {
            val funBody = StringBuffer("public ${simpleName.asString()}(")
            for (i in typeParameterList.indices) {
                funBody.append(K_TYPE.toString())
                // 最后一项无需追加分隔符。
                funBody.append(if (i == typeParameterList.lastIndex) ")" else ",")
            }
            val msg =
                "This class '$elementQualifiedName' must declare '$funBody' constructor fun"
            throw NoSuchElementException(msg)
        }
    }
}