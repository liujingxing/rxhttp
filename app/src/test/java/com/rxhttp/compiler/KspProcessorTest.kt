package com.rxhttp.compiler

import com.google.devtools.ksp.processing.CodeGenerator
import com.google.devtools.ksp.processing.Resolver
import com.google.devtools.ksp.symbol.KSAnnotated
import com.google.devtools.ksp.symbol.KSClassDeclaration
import com.rxhttp.compiler.ksp.getParserTypeParam
import com.tschuchort.compiletesting.KotlinCompilation
import com.tschuchort.compiletesting.SourceFile
import com.tschuchort.compiletesting.kspSourcesDir
import com.tschuchort.compiletesting.symbolProcessorProviders
import org.jetbrains.kotlin.compiler.plugin.ExperimentalCompilerApi
import org.junit.Assert
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import rxhttp.wrapper.annotation.Parser
import java.io.File

/**
 * User: ljx
 * Date: 2023/8/27
 * Time: 17:04
 */
@RunWith(JUnit4::class)
class KspProcessorTest {
    // 验证真实 KSP 处理器为测试解析器生成 Await 和 Flow 入口。
    @OptIn(ExperimentalCompilerApi::class)
    @Test
    fun testKspProvider() {
        val compilation = parserCompilation().apply {
            symbolProcessorProviders = listOf(KspProvider())
        }
        val result = compilation.compile()
        Assert.assertEquals(result.messages, KotlinCompilation.ExitCode.OK, result.exitCode)
        // 生成方法保留 @Parser 中小写的 test 别名。
        val generated = compilation.kspSourcesDir.walk().filter { it.extension == "kt" }
            .joinToString("\n") { it.readText() }
        Assert.assertTrue("缺少 Await 扩展", "toAwaittest(" in generated)
        Assert.assertTrue("缺少 Flow 扩展", "toFlowtest(" in generated)
    }

    // 验证跨层泛型替换保留响应容器和元素的可空性。
    @OptIn(ExperimentalCompilerApi::class)
    @Test
    fun testKspProvider1() {
        val compilation = parserCompilation().apply {
            symbolProcessorProviders = listOf(processorProviderOf {
                TestSymbolProcessor(it.codeGenerator)
            })
        }
        val result = compilation.compile()
        Assert.assertEquals(result.messages, KotlinCompilation.ExitCode.OK, result.exitCode)
        Assert.assertEquals("com.example.httpsender.entity.Response<B?>?", parserType)
    }

    private var parserType: String? = null

    inner class TestSymbolProcessor(codeGenerator: CodeGenerator) :
        AbstractTestSymbolProcessor(codeGenerator) {
        // 收集测试解析器的类型信息。
        override fun process(resolver: Resolver): List<KSAnnotated> {
            resolver.getSymbolsWithAnnotation(Parser::class.java.name).forEach {
                // 测试只处理类声明。
                if (it is KSClassDeclaration) {
                    parserType = it.getParserTypeParam().toString()
                }
            }
            return emptyList()
        }
    }

    // 仅为 KSP 提供解析器夹具和 Java 类型，隔离宿主应用中版本更高的 Kotlin 元数据。
    @OptIn(ExperimentalCompilerApi::class)
    private fun parserCompilation() = KotlinCompilation().apply {
        kotlinStdLibJar = null
        kotlinReflectJar = null
        val dependencies = listOf(Parser::class.java, rxhttp.wrapper.parse.TypeParser::class.java,
            rxhttp.wrapper.parse.Parser::class.java, com.example.httpsender.entity.Response::class.java)
        // 只复制需要的 Java 字节码，避免将整个应用及运行库加入内嵌编译器的类路径。
        val classes = workingDir.resolve("fixture")
        for (type in dependencies) {
            val path = type.name.replace('.', '/') + ".class"
            val target = classes.resolve(path)
            checkNotNull(target.parentFile).mkdirs()
            requireNotNull(type.getResourceAsStream("/$path")).use { target.writeBytes(it.readBytes()) }
        }
        classpaths = listOf(classes)
        val directory = File("src/test/java/com/rxhttp/compiler")
        sources = listOf("TestParser1.kt", "TestParser2.kt").map { SourceFile.fromPath(directory.resolve(it)) }
    }
}
