package com.rxhttp.compiler.ksp

import com.google.devtools.ksp.KspExperimental
import com.google.devtools.ksp.getAnnotationsByType
import com.google.devtools.ksp.isPublic
import com.google.devtools.ksp.processing.KSPLogger
import com.google.devtools.ksp.processing.Resolver
import com.google.devtools.ksp.symbol.ClassKind
import com.google.devtools.ksp.symbol.KSClassDeclaration
import com.google.devtools.ksp.symbol.KSFile
import com.google.devtools.ksp.symbol.KSPropertyDeclaration
import com.google.devtools.ksp.symbol.KSVisitorVoid
import com.google.devtools.ksp.symbol.Modifier
import com.rxhttp.compiler.rxhttpKClass
import com.squareup.kotlinpoet.FunSpec
import com.squareup.kotlinpoet.TypeVariableName
import rxhttp.wrapper.annotation.Domain
import java.util.*

/**
 * User: ljx
 * Date: 2021/10/16
 * Time: 20:17
 */
class DomainVisitor(
    private val resolver: Resolver,
    private val logger: KSPLogger
) : KSVisitorVoid(enableNewFeatures = true) {

    private val elementMap = LinkedHashMap<String, KSPropertyDeclaration>()

    val originatingKSFiles: List<KSFile>
        get() = elementMap.values.map { it.containingFile!! }

    // 收集带注解的属性并检查声明。
    @KspExperimental
    override fun visitPropertyDeclaration(property: KSPropertyDeclaration, data: Unit) {
        try {
            property.checkDomainProperty(resolver)
            val annotation = property.getAnnotationsByType(Domain::class).firstOrNull()
            var name = annotation?.name
            // 注解未指定名称时从声明名推导生成入口。
            if (name.isNullOrBlank()) {
                name = property.simpleName.asString().firstLetterUpperCase()
            }
            // 防止同名声明覆盖已收集的配置。
            if (elementMap.containsKey(name)) {
                val msg =
                    "The variable '${property.simpleName.asString()}' in the @Domain annotation 'name = $name' is duplicated"
                throw NoSuchElementException(msg)
            }
            elementMap[name] = property
        } catch (e: NoSuchElementException) {
            logger.error(e, property)
        }
    }


    //对url添加域名方法
    fun getFunList(): List<FunSpec> {
        val typeVariableR = TypeVariableName("R", rxhttpKClass.parameterizedBy("P", "R")) //泛型R
        return elementMap.mapNotNull { entry ->
            val key = entry.key
            val ksProperty = entry.value
            val memberName = ksProperty.toMemberName()
            FunSpec.builder("setDomainTo${key}IfAbsent")
                .addCode("return setDomainIfAbsent(%M)", memberName)
                .returns(typeVariableR)
                .build()
        }
    }
}

// 校验域名属性的类型和可见性。
@Throws(NoSuchElementException::class)
fun KSPropertyDeclaration.checkDomainProperty(resolver: Resolver) {
    val variableName = simpleName.asString()

    val className = "kotlin.String"
    // 确认属性类型符合注解约定。
    if (!type.resolve().instanceOf(className, resolver)) {
        throw NoSuchElementException("The variable '$variableName' must be String")
    }

    var curParent = parent
    while (curParent is KSClassDeclaration) {
        // 外层类型必须对生成代码可见。
        if (!curParent.isPublic()) {
            val msg = "The class '${curParent.qualifiedName?.asString()}' must be public"
            throw NoSuchElementException(msg)
        }
        curParent = curParent.parent
    }

    // 生成代码不能访问非公开声明。
    if (!isPublic()) {
        throw NoSuchElementException("The variable '$variableName' must be public")
    }

    // Java属性必须支持静态访问。
    if (isJava() && Modifier.JAVA_STATIC !in modifiers) {
        throw NoSuchElementException("The variable '$variableName' must be static")
    }

    // Kotlin属性按对象声明规则检查。
    if (isKotlin()) {
        val parent = parent
        //在kt文件里，说明是顶级变量，属于合法，直接返回
        if (parent is KSFile) return
        //在伴生对象里面，是合法的，直接返回
        if ((parent as? KSClassDeclaration)?.isCompanionObject == true) return

        // 限制属性所属的对象作用域。
        if ((parent as? KSClassDeclaration)?.classKind != ClassKind.OBJECT) {
            //必需要声明在object对象里
            throw NoSuchElementException("The variable '$variableName' must be declared in the object")
        }
    }
}
