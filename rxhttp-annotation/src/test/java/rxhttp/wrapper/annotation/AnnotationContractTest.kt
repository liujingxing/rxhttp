package rxhttp.wrapper.annotation

import java.lang.annotation.ElementType
import java.lang.annotation.Retention
import java.lang.annotation.RetentionPolicy
import java.lang.annotation.Target
import org.junit.Assert.*
import org.junit.Test

/**
 * - Author: liujingxing
 * - Date: 2026-12-14 16:23:59 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
class AnnotationContractTest {
    // 字段配置和类型扩展应限制在各自的声明位置，并在字节码中保留。
    @Test
    fun targetsAndRetention() {
        for (type in listOf(Converter::class.java, Domain::class.java, DefaultDomain::class.java, OkClient::class.java)) {
            verifyTarget(type, ElementType.FIELD)
        }
        verifyTarget(Param::class.java, ElementType.TYPE)
        verifyTarget(Parser::class.java, ElementType.TYPE)
    }

    // 同时检查目标集合和保留期，避免处理器扫描到意外的声明。
    private fun verifyTarget(type: Class<*>, target: ElementType) {
        assertArrayEquals(type.name, arrayOf(target), type.getAnnotation(Target::class.java).value)
        assertEquals(type.name, RetentionPolicy.CLASS, type.getAnnotation(Retention::class.java).value)
    }

    // 配置字段允许推导名称，工厂和解析器要求显式提供名称。
    @Test
    fun defaultsAndRequiredNames() {
        for (type in listOf(Converter::class.java, Domain::class.java, OkClient::class.java)) {
            assertEquals("", type.getMethod("name").defaultValue)
            assertEquals("", type.getMethod("className").defaultValue)
        }
        assertNull(Param::class.java.getMethod("methodName").defaultValue)
        assertNull(Parser::class.java.getMethod("name").defaultValue)
        assertArrayEquals(emptyArray<Class<*>>(), Parser::class.java.getMethod("wrappers").defaultValue as Array<*>)
    }
}
