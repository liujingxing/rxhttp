package com.rxhttp.compiler.javac

import com.rxhttp.compiler.rxhttpClass
import com.squareup.javapoet.ClassName
import com.squareup.javapoet.MethodSpec
import com.squareup.javapoet.TypeVariableName
import rxhttp.wrapper.annotation.Converter
import java.util.*
import javax.annotation.processing.Messager
import javax.lang.model.element.Modifier
import javax.lang.model.element.TypeElement
import javax.lang.model.element.VariableElement
import javax.lang.model.util.Types

class ConverterVisitor(
    private val types: Types,
    private val logger: Messager
) {

    private val elementMap = LinkedHashMap<String, VariableElement>()

    // 校验并收集Converter声明供后续生成。
    fun add(element: VariableElement) {
        try {
            element.checkConverterValidClass(types)
            val annotation = element.getAnnotation(Converter::class.java)
            var name = annotation.name
            // 注解未指定名称时从声明名推导生成入口。
            if (name.isBlank()) {
                name = element.simpleName.toString().firstLetterUpperCase()
            }
            // 防止同名声明覆盖已收集的配置。
            if (elementMap.containsKey(name)) {
                val msg =
                    "The variable '${element.simpleName}' in the @Converter annotation 'name = $name' is duplicated"
                throw NoSuchElementException(msg)
            }
            elementMap[name] = element
        } catch (e: NoSuchElementException) {
            logger.error(e.message, element)
        }
    }

    // 收集可供调用方使用的方法。
    fun getMethodList(): List<MethodSpec> {
        val typeVariableR = TypeVariableName.get("R", rxhttpClass)     //泛型R
        return elementMap.mapNotNull { entry ->
            val key = entry.key
            val variableElement = entry.value
            val className = ClassName.get(variableElement.enclosingElement.asType())
            MethodSpec.methodBuilder("set$key")
                .addModifiers(Modifier.PUBLIC)
                .addStatement("return setConverter(\$T.${variableElement.simpleName})", className)
                .returns(typeVariableR)
                .build()
        }
    }
}

// 校验转换器的类型和可见性。
@Throws(NoSuchElementException::class)
private fun VariableElement.checkConverterValidClass(types: Types) {
    val variableName = simpleName.toString()

    val className = "rxhttp.wrapper.callback.IConverter"
    val typeElement = types.asElement(asType()) as? TypeElement
    // 校验注解目标的接口类型。
    if (!typeElement.instanceOf(className, types)) {
        throw NoSuchElementException("The variable '$variableName' must be IConverter")
    }

    var curParent = enclosingElement
    while (curParent is TypeElement) {
        // 外层类型必须对生成代码可见。
        if (!curParent.modifiers.contains(Modifier.PUBLIC)) {
            val msg = "The class '${curParent.qualifiedName}' must be public"
            throw NoSuchElementException(msg)
        }
        curParent = curParent.enclosingElement
    }

    // 生成代码只能引用公开成员。
    if (!modifiers.contains(Modifier.PUBLIC)) {
        val msg =
            "The variable '$variableName' must be public, please add @JvmField annotation if you use kotlin"
        throw NoSuchElementException(msg)
    }
    // 通过类名访问的成员必须是静态成员。
    if (!modifiers.contains(Modifier.STATIC)) {
        throw NoSuchElementException("The variable '$variableName' must be static")
    }
}

