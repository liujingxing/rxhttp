package com.rxhttp.compiler.ksp

import com.google.devtools.ksp.processing.KSPLogger
import com.google.devtools.ksp.processing.Resolver
import com.google.devtools.ksp.symbol.KSFile
import com.google.devtools.ksp.symbol.KSPropertyDeclaration
import com.google.devtools.ksp.symbol.KSVisitorVoid
import com.squareup.kotlinpoet.FunSpec
import com.squareup.kotlinpoet.KModifier

/**
 * User: ljx
 * Date: 2021/10/17
 * Time: 12:30
 */
class DefaultDomainVisitor(
    private val resolver: Resolver,
    private val logger: KSPLogger
) : KSVisitorVoid(enableNewFeatures = true) {

    private var property: KSPropertyDeclaration? = null

    val originatingKSFile: KSFile?
        get() = property?.containingFile

    // 收集带注解的属性并检查声明。
    override fun visitPropertyDeclaration(property: KSPropertyDeclaration, data: Unit) {
        try {
            // 默认属性只能声明一次。
            if (this.property != null) {
                val msg = "@DefaultDomain annotations can only be used once"
                throw NoSuchElementException(msg)
            }
            property.checkDomainProperty(resolver)
            this.property = property
        } catch (e: NoSuchElementException) {
            logger.error(e, property)
        }
    }

    //对url添加域名方法
    fun getFun(): FunSpec {
        val methodBuilder = FunSpec.builder("addDefaultDomainIfAbsent")
            .addKdoc("给Param设置默认域名(如果缺席的话)，此方法会在请求发起前，被RxHttp内部调用\n")
            .addModifiers(KModifier.PRIVATE)
        property?.let { ksProperty ->
            val memberName = ksProperty.toMemberName()
            methodBuilder.addCode("""
                val originUrl = param.simpleUrl
                if (originUrl.startsWith("http")) return
                setDomainIfAbsent(%M)
            """.trimIndent(), memberName)
        }
        return methodBuilder.build()
    }
}