package com.rxhttp.compiler

import okhttp3.OkHttpClient
import okio.Buffer
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import rxhttp.wrapper.annotation.Domain
import rxhttp.wrapper.param.FormParam
import java.io.File
import java.io.StringWriter
import javax.tools.ToolProvider

/**
 * - Author: liujingxing
 * - Date: 2026-12-14 16:11:01 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
class JavacGenerationTest {
    @get:Rule val folder = TemporaryFolder()

    // 将六类注解交给实际的 Java 注解处理器，不依赖示例的 KSP 输出。
    @Test
    fun generateCustomApi() {
        val root = folder.newFolder()
        val source = File(root, "Api.java")
        source.writeText("""
            package fixture;
            import rxhttp.wrapper.annotation.*;
            public class Api {
                @DefaultDomain public static String base = "https://example.org/";
                @Domain(name="Backup", className="Mirror") public static String backup = base;
                @OkClient(name="Local", className="Mirror") public static okhttp3.OkHttpClient client;
                @Converter(name="Custom", className="Mirror") public static rxhttp.wrapper.callback.IConverter codec;
                @Param(methodName="submit")
                public static class Submit extends rxhttp.wrapper.param.FormParam {
                    public Submit(String url) { super(url, rxhttp.wrapper.param.Method.POST); }
                }
                @Parser(name="Text")
                public static class Text extends rxhttp.wrapper.parse.TypeParser<String> {
                    public Text() {}
                    public String onParse(okhttp3.Response response) { return "ok"; }
                }
            }
        """.trimIndent())
        // Gradle 测试进程使用独立类加载器，仅向 javac 暴露生成代码所需的依赖。
        val deps = listOf(FormParam::class.java, Domain::class.java, OkHttpClient::class.java,
            Buffer::class.java, Unit::class.java, org.jetbrains.annotations.NotNull::class.java,
            com.google.gson.Gson::class.java, kotlinx.coroutines.Job::class.java)
        val paths = deps.map { File(requireNotNull(it.protectionDomain).codeSource.location.toURI()) }
        val compiler = ToolProvider.getSystemJavaCompiler()
        val log = StringWriter()
        compiler.getStandardFileManager(null, null, null).use { manager ->
            val options = listOf("-proc:only", "-classpath", paths.joinToString(File.pathSeparator),
                "-d", root.path, "-s", root.path, "-Arxhttp_package=fixture.generated",
                "-Arxhttp_android_platform=false")
            val task = compiler.getTask(log, manager, null, options, null, manager.getJavaFileObjects(source))
            task.setProcessors(listOf(JavacProcessor()))
            val success = task.call()
            assertTrue(log.toString(), success)
        }
        val api = File(root, "fixture/generated/RxHttp.java").readText()
        listOf("submit(", "setDomainToBackupIfAbsent", "setLocal", "setCustom", "Api.base").forEach {
            assertTrue("缺少生成入口 $it", api.contains(it))
        }
        assertTrue(root.walk().any { it.name == "RxMirrorHttp.java" })
        assertTrue(root.walk().filter { it.extension == "kt" }.any { "toAwaitText" in it.readText() })
    }
}
