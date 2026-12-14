package com.rxhttp.compiler.ksp

import com.google.devtools.ksp.KspExperimental
import com.google.devtools.ksp.getConstructors
import com.google.devtools.ksp.getDeclaredFunctions
import com.google.devtools.ksp.isAbstract
import com.google.devtools.ksp.isPublic
import com.google.devtools.ksp.processing.CodeGenerator
import com.google.devtools.ksp.processing.KSPLogger
import com.google.devtools.ksp.processing.Resolver
import com.google.devtools.ksp.symbol.KSClassDeclaration
import com.google.devtools.ksp.symbol.KSFile
import com.google.devtools.ksp.symbol.Modifier
import com.google.devtools.ksp.symbol.KSVisitorVoid
import com.rxhttp.compiler.K_TYPE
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

    private val ksClassMap = LinkedHashMap<String, Pair<KSClassDeclaration, Boolean>>()

    // 收集解析器声明及构造参数。
    @KspExperimental
    override fun visitClassDeclaration(classDeclaration: KSClassDeclaration, data: Unit) {
        try {
            val hasFactory = classDeclaration.hasCreateFactory()
            classDeclaration.checkParserValidClass(resolver, hasFactory)
            // 跳过没有解析器注解的声明。
            val annotation = classDeclaration.annotation(Parser::class.java.name) ?: return
            val name = annotation.stringArgument("name").ifBlank { classDeclaration.simpleName.asString() }
            ksClassMap[name] = classDeclaration to hasFactory
        } catch (e: NoSuchElementException) {
            logger.error(e, classDeclaration)
        }
    }

    // 生成可公开调用的函数列表。
    @KspExperimental
    fun generateExtensions(codeGenerator: CodeGenerator, defaultKsFile: KSFile?) {
        val extensions = RxHttpExtensions()
        ksClassMap.forEach { (alias, parser) ->
            val (declaration, hasFactory) = parser
            extensions.generateRxHttpExtendFun(declaration, alias, hasFactory)
        }
        extensions.generateClassFile(codeGenerator, defaultKsFile)
    }
}

// 在生成调用入口前检查解析器类的可用性。
@Throws(NoSuchElementException::class)
private fun KSClassDeclaration.checkParserValidClass(resolver: Resolver, hasFactory: Boolean) {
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

    // 工厂自行构造完整类型，其他泛型解析器仍需接收 KType。
    val count = typeParameters.size
    if (!hasFactory && count > 0 && getConstructors().none { it.isValid(count) }) {
        val signature = List(count) { K_TYPE }.joinToString()
        throw NoSuchElementException(
            "Parser '$elementQualifiedName' needs a public constructor ($signature) or a public companion create() factory."
        )
    }
}

// 只接受无参工厂，工厂类型参数必须按声明顺序原样传给当前解析器。
private fun KSClassDeclaration.hasCreateFactory(): Boolean {
    val companion = declarations.filterIsInstance<KSClassDeclaration>()
        .firstOrNull { it.isCompanionObject && it.isPublic() } ?: return false
    return companion.getDeclaredFunctions().any { factory ->
        // 排除无法直接从生成的普通扩展中调用的同名函数。
        if (factory.simpleName.asString() != "create" || !factory.isPublic() ||
            factory.extensionReceiver != null || Modifier.SUSPEND in factory.modifiers ||
            factory.parameters.isNotEmpty() || factory.typeParameters.size != typeParameters.size
        ) return@any false
        // 排除返回其他类型、可空值或固定泛型实参的工具方法。
        val result = factory.returnType?.resolve() ?: return@any false
        result.declaration == this && !result.isMarkedNullable &&
            result.arguments.size == typeParameters.size &&
            result.arguments.withIndex().all { (index, argument) ->
                val type = argument.type?.resolve() ?: return@all false
                !type.isMarkedNullable && type.declaration == factory.typeParameters[index]
            }
    }
}
