package com.rxhttp.compiler.javac

import com.rxhttp.compiler.J_ARRAY_TYPE
import com.rxhttp.compiler.J_TYPE
import com.squareup.javapoet.AnnotationSpec
import com.squareup.javapoet.ArrayTypeName
import com.squareup.javapoet.ClassName
import com.squareup.javapoet.MethodSpec
import com.squareup.javapoet.ParameterSpec
import com.squareup.javapoet.TypeVariableName
import rxhttp.wrapper.annotation.Parser
import java.util.*
import javax.annotation.processing.Filer
import javax.annotation.processing.Messager
import javax.lang.model.element.Modifier
import javax.lang.model.element.TypeElement
import javax.lang.model.util.Types

class ParserVisitor(private val logger: Messager) {

    private val elementMap = LinkedHashMap<String, TypeElement>()

    // 校验并收集Parser声明供后续生成。
    fun add(element: TypeElement, types: Types) {
        try {
            element.checkParserValidClass(types)
            val annotation = element.getAnnotation(Parser::class.java)
            val name: String = annotation.name
            // 拒绝空名称以保证生成的标识符有效。
            if (name.isBlank()) {
                val msg = "methodName() in @${Parser::class.java.simpleName} for class " +
                        "${element.qualifiedName} is null or empty! that's not allowed"
                throw NoSuchElementException(msg)
            }
            elementMap[name] = element
        } catch (e: NoSuchElementException) {
            logger.error(e.message, element)
        }
    }

    // 收集可供调用方使用的方法。
    fun getMethodList(filer: Filer): List<MethodSpec> {
        val methodList = ArrayList<MethodSpec>()
        val rxHttpExtensions = RxHttpExtensions()
        //遍历自定义解析器
        elementMap.forEach { (parserAlias, typeElement) ->
            //生成kotlin编写的toAwaitXxx/toFlowXxx方法
            rxHttpExtensions.generateRxHttpExtendFun(typeElement, parserAlias)
            methodList.addAll(typeElement.wrapperMethods())
        }
        rxHttpExtensions.generateClassFile(filer)
        return methodList
    }
}

private fun TypeElement.wrapperMethods(): List<MethodSpec> {
    val methodList = ArrayList<MethodSpec>()
    //onParser方法返回类型
    val onParserFunReturnType = findOnParserFunReturnType() ?: return emptyList()
    val typeVariableNames = typeParameters.map { TypeVariableName.get(it) }
    val typeCount = typeVariableNames.size  //泛型数量
    val customParser = ClassName.get(this)

    //遍历构造方法
    for (constructor in getConstructors()) {
        // 跳过无法接收泛型信息的构造函数。
        if (!constructor.isValid(typeCount)) continue

        //原始参数
        val originParameterSpecs = constructor.parameters.map { ParameterSpec.get(it) }
        //将原始参数里的第一个Type数组或Type类型可变参数转换为n个Type类型参数，n为泛型数量
        val typeParameterSpecs = originParameterSpecs.flapTypeParameterSpecs(typeVariableNames)
        val varargs = constructor.isVarArgs && typeParameterSpecs.last().type is ArrayTypeName

        // 单类型变量可直接作为解析结果。
        if (typeCount == 1 && onParserFunReturnType is TypeVariableName) {
            val t = TypeVariableName.get("T")
            val typeUtil = ClassName.get("rxhttp.wrapper.utils", "TypeUtil")
            val okResponseParser = ClassName.get("rxhttp.wrapper.parse", "OkResponseParser")
            val parserClass = okResponseParser.peerClass("Parser").parameterizedBy(t)

            val suppressAnnotation = AnnotationSpec.builder(SuppressWarnings::class.java)
                .addMember("value", "\$S", "unchecked")
                .build()

            val firstParamName = typeParameterSpecs.first().name
            val paramNames = typeParameterSpecs.toParamNames(originParameterSpecs, typeCount)
                .replace(firstParamName, "actualType")

            MethodSpec.methodBuilder("wrap${customParser.simpleName()}")
                .addModifiers(Modifier.PUBLIC, Modifier.STATIC)
                .addAnnotation(suppressAnnotation)
                .addTypeVariable(t)
                .addParameters(typeParameterSpecs)
                .varargs(varargs)
                .returns(parserClass)
                .addCode(
                    $$"""
                    Type actualType = $T.getActualType($$firstParamName);
                    if (actualType == null) actualType = $$firstParamName;
                    $T parser = new $T($$paramNames);
                    return actualType == $$firstParamName ? parser : new $T(parser);
                """.trimIndent(), typeUtil, customParser, customParser, okResponseParser
                ).build().apply { methodList.add(this) }
        }
    }
    return methodList
}

// 将类型数组展开为独立形参。
private fun List<ParameterSpec>.flapTypeParameterSpecs(
    typeVariableNames: List<TypeVariableName>
): List<ParameterSpec> {
    val parameterSpecs = mutableListOf<ParameterSpec>()
    forEachIndexed { index, parameterSpec ->
        val firstParamType = parameterSpec.type
        //对于kapt，数组类型或可变参数类型，得到的皆为数组类型，所以这里无需跟ksp一样判断可变参数类型
        if (index == 0 && firstParamType == J_ARRAY_TYPE && typeVariableNames.isNotEmpty()) {
            typeVariableNames.mapTo(parameterSpecs) {
                val variableName = "${it.name.lowercase(Locale.getDefault())}Type"
                ParameterSpec.builder(J_TYPE, variableName).build()
            }
        } else {
            parameterSpecs.add(parameterSpec)
        }
    }
    return parameterSpecs
}

// 拼接调用参数并保留展开运算符。
private fun List<ParameterSpec>.toParamNames(
    originParamsSpecs: List<ParameterSpec>,
    typeCount: Int
): String {
    val isArrayType = typeCount > 0 && originParamsSpecs.first().type == J_ARRAY_TYPE
    val paramNames = StringBuilder()
    // 用数组承载多个运行时类型。
    if (isArrayType) {
        paramNames.append("new Type[]{")
    }
    forEachIndexed { index, parameterSpec ->
        // 后续参数之间插入分隔符。
        if (index > 0) paramNames.append(", ")
        paramNames.append(parameterSpec.name)
        // 在最后一个类型参数后结束数组。
        if (isArrayType && index == typeCount - 1) {
            paramNames.append("}")
        }
    }
    return paramNames.toString()
}
// 校验解析器声明及其泛型约束。
@Throws(NoSuchElementException::class)
private fun TypeElement.checkParserValidClass(types: Types) {
    val elementQualifiedName = qualifiedName.toString()
    // 生成代码只能引用公开成员。
    if (!modifiers.contains(Modifier.PUBLIC)) {
        throw NoSuchElementException("The class '$elementQualifiedName' must be public")
    }
    // 抽象类无法直接实例化。
    if (modifiers.contains(Modifier.ABSTRACT)) {
        val msg =
            "The class '$elementQualifiedName' is abstract. You can't annotate abstract classes with @${Parser::class.java.simpleName}"
        throw NoSuchElementException(msg)
    }

    val className = "rxhttp.wrapper.parse.Parser"
    // 确认声明继承约定的基类。
    if (!instanceOf(className, types)) {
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
            val method = StringBuffer("public ${simpleName}(")
            for (i in typeParameterList.indices) {
                method.append("java.lang.reflect.Type")
                // 最后一项无需追加分隔符。
                method.append(if (i == typeParameterList.lastIndex) ")" else ",")
            }
            val msg =
                "This class '$elementQualifiedName' must declare '$method' constructor method"
            throw NoSuchElementException(msg)
        }
    }
}