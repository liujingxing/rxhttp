package com.rxhttp.compiler

import com.google.devtools.ksp.processing.SymbolProcessorProvider
import com.rxhttp.compiler.common.*
import com.rxhttp.compiler.ksp.convert
import com.squareup.kotlinpoet.LIST
import com.squareup.kotlinpoet.STRING
import com.squareup.kotlinpoet.ParameterizedTypeName.Companion.parameterizedBy
import com.squareup.kotlinpoet.INT
import com.squareup.kotlinpoet.KModifier
import com.squareup.kotlinpoet.ParameterSpec
import com.squareup.kotlinpoet.TypeVariableName
import org.junit.Assert.*
import org.junit.Test
import rxhttp.wrapper.annotation.*
import java.lang.annotation.Retention
import java.lang.annotation.RetentionPolicy
import java.util.ServiceLoader

/**
 * - Author: liujingxing
 * - Date: 2026-12-14 16:09:46 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
class CompilerContractTest {
    // 验证 KSP 可发现编译器，且注解保留在编译产物中。
    @Test
    fun annotationRegistration() {
        val annotations = setOf(DefaultDomain::class.java,
            Domain::class.java, KtorClient::class.java, Param::class.java, Parser::class.java)
        val providers = ServiceLoader.load(SymbolProcessorProvider::class.java, KspProvider::class.java.classLoader)
        assertTrue(providers.any { it is KspProvider })
        annotations.forEach { assertEquals(RetentionPolicy.CLASS, it.getAnnotation(Retention::class.java)?.value) }
        assertEquals("rxhttp.wrapper.param", defaultPackageName)
    }

    // 公共和 JVM 源码统一使用 KType，测试结束后恢复生成上下文。
    @Test
    fun platformSelection() {
        val previous = commonSources
        try {
            val types = listOf(TypeVariableName("T"))
            commonSources = true
            assertEquals("typeOf<T>()", types.getTypeOfString())
            commonSources = false
            assertEquals("typeOf<T>()", types.getTypeOfString())
        } finally {
            commonSources = previous
        }
        assertTrue("3.10.0".versionCompare("3.9.0") > 0)
        assertTrue("3.1".versionCompare("3.1.0") < 0)
        assertEquals(0, "3.1".versionCompare("3.1"))
    }

    // KSP 替换嵌套类型变量时应分别保留容器与元素的可空性。
    @Test
    fun nestedParserTypes() {
        val element = TypeVariableName("T").copy(nullable = true)
        val nested = LIST.parameterizedBy(element).copy(nullable = true)
        val expected = LIST.parameterizedBy(STRING.copy(nullable = true)).copy(nullable = true)
        assertEquals(expected, nested.convert(mapOf("T" to STRING)))
        assertEquals(nested, nested.convert(mapOf("R" to INT)))
        assertSame(nested, nested.convert(null))
    }

    // 可变参数转发要展开数组，泛型列表为空时不能生成空尖括号。
    @Test
    fun generatedArguments() {
        val params = listOf(ParameterSpec.builder("first", INT).build(),
            ParameterSpec.builder("rest", INT).addModifiers(KModifier.VARARG).build())
        assertEquals("(first, *rest)", params.toParamNames("(", ")"))
        assertEquals("", emptyList<TypeVariableName>().getTypeVariableString())
        val types = listOf(TypeVariableName("T"), TypeVariableName("R"))
        assertEquals("<T, R>", types.getTypeVariableString())
        assertEquals("typeOf<T>(), typeOf<R>()", types.getTypeOfString())
    }
}
