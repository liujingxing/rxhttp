package com.rxhttp.compiler.ksp

import com.google.devtools.ksp.KspExperimental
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
import com.rxhttp.compiler.commonSources
import com.rxhttp.compiler.common.flapTypeParameterSpecTypes
import com.rxhttp.compiler.common.isArrayType
import com.squareup.kotlinpoet.AnnotationSpec
import com.squareup.kotlinpoet.ClassName
import com.squareup.kotlinpoet.CodeBlock
import com.squareup.kotlinpoet.FunSpec
import com.squareup.kotlinpoet.ParameterSpec
import com.squareup.kotlinpoet.ParameterizedTypeName.Companion.parameterizedBy
import com.squareup.kotlinpoet.TypeVariableName
import com.squareup.kotlinpoet.ksp.addOriginatingKSFile
import com.squareup.kotlinpoet.ksp.toClassName
import com.squareup.kotlinpoet.ksp.toTypeParameterResolver
import com.squareup.kotlinpoet.ksp.toTypeVariableName
import rxhttp.wrapper.annotation.Parser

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

    @KspExperimental
    override fun visitClassDeclaration(classDeclaration: KSClassDeclaration, data: Unit) {
        try {
            classDeclaration.checkParserValidClass(resolver)
            val annotation = classDeclaration.annotation(Parser::class.java.name) ?: return
            val name = annotation.stringArgument("name").ifBlank { classDeclaration.simpleName.asString() }
            ksClassMap[name] = classDeclaration
        } catch (e: NoSuchElementException) {
            logger.error(e, classDeclaration)
        }
    }

    @KspExperimental
    fun generateExtensions(codeGenerator: CodeGenerator, defaultKsFile: KSFile?): List<FunSpec> {
        val extensions = RxHttpExtensions()
        val wrappers = ksClassMap.flatMap { (alias, parser) ->
            extensions.generateRxHttpExtendFun(parser, alias)
            parser.wrapperFunctions()
        }
        extensions.generateClassFile(codeGenerator, defaultKsFile)
        return wrappers
    }
}

@KspExperimental
private fun KSClassDeclaration.wrapperFunctions(): List<FunSpec> {
    if (typeParameters.size != 1 || getParserTypeParam() !is TypeVariableName) return emptyList()

    val customParser = toClassName()
    val typeVariables = typeParameters.map { it.toTypeVariableName() }
    val classTypeParams = typeParameters.toTypeParameterResolver()
    val t = TypeVariableName("T")
    val okResponse = ClassName("rxhttp.wrapper.entity", "OkResponse")
    val okResponseParser = ClassName("rxhttp.wrapper.parse", "OkResponseParser")
    val parserType = okResponseParser.peerClass("Parser").parameterizedBy(t)

    return getConstructors().filter { it.isValid(typeVariables.size) }.map { constructor ->
        val functionTypeParams = constructor.typeParameters.toTypeParameterResolver(classTypeParams)
        val parameters = constructor.parameters.map { it.toKParameterSpec(functionTypeParams) }
        val wrapperParameters = parameters.flapTypeParameterSpecTypes(typeVariables)
        val typeParameter = wrapperParameters.first().name
        val actualTypeExpression = if (commonSources) {
            CodeBlock.of(
                "if (%L.classifier == %T::class) %L.arguments.singleOrNull()?.type ?: %L else %L",
                typeParameter, okResponse, typeParameter, typeParameter, typeParameter
            )
        } else {
            val typeUtil = ClassName("rxhttp.wrapper.utils", "TypeUtil")
            CodeBlock.of("%T.getActualType(%L) ?: %L", typeUtil, typeParameter, typeParameter)
        }
        val arguments = wrapperParameters.toParamNames(parameters.first().isArrayType())

        FunSpec.builder("wrap${customParser.simpleName}")
            .addOriginatingKSFile(containingFile!!)
            .addAnnotation(AnnotationSpec.builder(Suppress::class).addMember("%S", "UNCHECKED_CAST").build())
            .addTypeVariable(t)
            .addParameters(wrapperParameters)
            .returns(parserType)
            .addCode(
                """
                    val actualType = %L
                    val parser = %T<Any>($arguments)
                    val actualParser = if (actualType == $typeParameter) parser else %T(parser)
                    return actualParser as Parser<T>
                """.trimIndent(), actualTypeExpression, customParser, okResponseParser
            )
            .build()
    }.toList()
}

private fun List<ParameterSpec>.toParamNames(isArrayType: Boolean): String =
    mapIndexed { index, parameter ->
        when {
            index == 0 && isArrayType -> "arrayOf(actualType)"
            index == 0 -> "actualType"
            parameter.isVararg() -> "*${parameter.name}"
            else -> parameter.name
        }
    }.joinToString()

@Throws(NoSuchElementException::class)
private fun KSClassDeclaration.checkParserValidClass(resolver: Resolver) {
    val elementQualifiedName = qualifiedName?.asString()
    if (!isPublic()) {
        throw NoSuchElementException("The class '$elementQualifiedName' must be public")
    }
    if (isAbstract()) {
        val msg =
            "The class '$elementQualifiedName' is abstract. You can't annotate abstract classes with @${Parser::class.java.simpleName}"
        throw NoSuchElementException(msg)
    }

    val className = "rxhttp.wrapper.parse.Parser"
    if (!asStarProjectedType().instanceOf(className, resolver)) {
        val msg =
            "The class '$elementQualifiedName' annotated with @${Parser::class.java.simpleName} must inherit from $className"
        throw NoSuchElementException(msg)
    }

    val typeParameterList = typeParameters
    val typeCount = typeParameterList.size
    if (typeCount > 0) {
        //查找带 java.lang.reflect.Type 参数的构造方法
        val isValid = getConstructors().any { it.isValid(typeCount) }
        if (!isValid) {
            val funBody = StringBuffer("public ${simpleName.asString()}(")
            for (i in typeParameterList.indices) {
                funBody.append(K_TYPE.toString())
                funBody.append(if (i == typeParameterList.lastIndex) ")" else ",")
            }
            val msg =
                "This class '$elementQualifiedName' must declare '$funBody' constructor fun"
            throw NoSuchElementException(msg)
        }
    }
}
