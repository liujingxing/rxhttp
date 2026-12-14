package com.rxhttp.compiler

import com.rxhttp.compiler.common.*
import com.rxhttp.compiler.ksp.convert
import com.squareup.kotlinpoet.LIST
import com.squareup.kotlinpoet.STRING
import com.squareup.kotlinpoet.ParameterizedTypeName.Companion.parameterizedBy
import com.rxhttp.compiler.kapt.maven.AnnotationRxJava2Processor
import com.rxhttp.compiler.kapt.maven.AnnotationRxJava3Processor
import com.squareup.kotlinpoet.INT
import com.squareup.kotlinpoet.KModifier
import com.squareup.kotlinpoet.ParameterSpec
import com.squareup.kotlinpoet.TypeVariableName
import org.junit.Assert.*
import org.junit.Test
import rxhttp.wrapper.annotation.*
import java.lang.annotation.Retention
import java.lang.annotation.RetentionPolicy

/**
 * - Author: liujingxing
 * - Date: 2026-12-14 16:09:46 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
class CompilerContractTest {
    // 注解清单与处理器注册必须同步，避免新增入口被静默忽略。
    @Test
    fun annotationRegistration() {
        val annotations = setOf(Converter::class.java, DefaultDomain::class.java,
            Domain::class.java, OkClient::class.java, Param::class.java, Parser::class.java)
        val processor = KaptProcessor()
        assertEquals(annotations.map { it.name }.toSet(), processor.supportedAnnotationTypes)
        annotations.forEach { assertEquals(RetentionPolicy.CLASS, it.getAnnotation(Retention::class.java)?.value) }
        assertTrue(processor.supportedOptions.containsAll(
            setOf(rxhttp_rxjava, rxhttp_package, rxhttp_android_platform, rxhttp_debug, rxhttp_incremental)))
        assertEquals("rxhttp.wrapper.param", defaultPackageName)
    }

    // Maven 处理器必须各自选择对应的大版本，且不依赖 Android 类。
    @Test
    fun platformSelection() {
        val v2 = AnnotationRxJava2Processor()
        val v3 = AnnotationRxJava3Processor()
        assertFalse(v2.isAndroidPlatform())
        assertFalse(v3.isAndroidPlatform())
        assertEquals("rxjava2", v2.getRxJavaVersion(emptyMap()))
        assertTrue(v3.getRxJavaVersion(emptyMap()).startsWith("3."))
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
        assertEquals("javaTypeOf<T>(), javaTypeOf<R>()", types.getTypeOfString())
    }
}
