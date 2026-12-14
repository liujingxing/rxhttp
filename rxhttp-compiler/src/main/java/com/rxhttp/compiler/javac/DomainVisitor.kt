package com.rxhttp.compiler.javac

import com.rxhttp.compiler.rxhttpClass
import com.squareup.javapoet.ClassName
import com.squareup.javapoet.MethodSpec
import com.squareup.javapoet.TypeVariableName
import rxhttp.wrapper.annotation.Domain
import java.util.*
import javax.annotation.processing.Messager
import javax.lang.model.element.Modifier
import javax.lang.model.element.TypeElement
import javax.lang.model.element.VariableElement
import javax.lang.model.util.Types

class DomainVisitor(
    private val types: Types,
    private val logger: Messager
) {

    private val elementMap = LinkedHashMap<String, VariableElement>()

    // 校验并收集Domain声明供后续生成。
    fun add(element: VariableElement) {
        try {
            element.checkVariableValidClass(types)
            val annotation = element.getAnnotation(Domain::class.java)
            var name: String = annotation.name
            // 注解未指定名称时从声明名推导生成入口。
            if (name.isBlank()) {
                name = element.simpleName.toString().firstLetterUpperCase()
            }
            // 防止同名声明覆盖已收集的配置。
            if (elementMap.containsKey(name)) {
                val msg =
                    "The variable '${element.simpleName}' in the @Domain annotation 'name = $name' is duplicated"
                throw NoSuchElementException(msg)
            }
            elementMap[name] = element
        } catch (e: NoSuchElementException) {
            logger.error(e.message, element)
        }
    }

    //对url添加域名方法
    fun getMethodList(): List<MethodSpec> {
        val typeVariableR = TypeVariableName.get("R", rxhttpClass)     //泛型R
        return elementMap.mapNotNull { entry ->
            val key = entry.key
            val variableElement = entry.value
            val className = ClassName.get(variableElement.enclosingElement.asType())
            MethodSpec.methodBuilder("setDomainTo${key}IfAbsent")
                .addModifiers(Modifier.PUBLIC)
                .addCode("return setDomainIfAbsent(\$T.${variableElement.simpleName});", className)
                .returns(typeVariableR)
                .build()
        }
    }
}

// 校验域名字段是否能被生成类访问。
@Throws(NoSuchElementException::class)
fun VariableElement.checkVariableValidClass(types: Types) {
    val variableName = simpleName.toString()

    val typeElement = types.asElement(asType()) as? TypeElement
    val className = "java.lang.String"
    // 校验注解目标的接口类型。
    if (!typeElement.instanceOf(className, types)) {
        throw NoSuchElementException("The variable '$variableName' must be String")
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