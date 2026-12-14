package com.rxhttp.compiler

import com.rxhttp.compiler.kapt.BaseRxHttpGenerator
import com.rxhttp.compiler.kapt.ClassHelper
import com.rxhttp.compiler.kapt.ConverterVisitor
import com.rxhttp.compiler.kapt.DefaultDomainVisitor
import com.rxhttp.compiler.kapt.DomainVisitor
import com.rxhttp.compiler.kapt.OkClientVisitor
import com.rxhttp.compiler.kapt.ParamsVisitor
import com.rxhttp.compiler.kapt.ParserVisitor
import com.rxhttp.compiler.kapt.RxHttpGenerator
import com.rxhttp.compiler.kapt.RxHttpWrapper
import rxhttp.wrapper.annotation.Converter
import rxhttp.wrapper.annotation.DefaultDomain
import rxhttp.wrapper.annotation.Domain
import rxhttp.wrapper.annotation.OkClient
import rxhttp.wrapper.annotation.Param
import rxhttp.wrapper.annotation.Parser
import javax.annotation.processing.AbstractProcessor
import javax.annotation.processing.Filer
import javax.annotation.processing.Messager
import javax.annotation.processing.ProcessingEnvironment
import javax.annotation.processing.RoundEnvironment
import javax.lang.model.SourceVersion
import javax.lang.model.element.TypeElement
import javax.lang.model.element.VariableElement
import javax.lang.model.util.Elements
import javax.lang.model.util.Types
import javax.tools.Diagnostic


/**
 * User: ljx
 * Date: 2019/3/21
 * Time: 20:36
 */
open class KaptProcessor : AbstractProcessor() {

    private lateinit var types: Types
    private lateinit var logger: Messager
    private lateinit var filer: Filer
    private lateinit var elementUtils: Elements
    private var debug = false
    private var processed = false
    private var incremental = true
    private var androidPlatform = true

    // 读取编译环境及处理器选项。
    @Synchronized
    override fun init(processingEnvironment: ProcessingEnvironment) {
        super.init(processingEnvironment)
        types = processingEnvironment.typeUtils
        logger = processingEnvironment.messager
        filer = processingEnvironment.filer
        elementUtils = processingEnvironment.elementUtils
        val options = processingEnvironment.options
        rxHttpPackage = options[rxhttp_package] ?: defaultPackageName
        incremental = (options[rxhttp_incremental] ?: "true").toBoolean()
        debug = options[rxhttp_debug].toBoolean()
        androidPlatform = (options[rxhttp_android_platform] ?: "true").toBoolean()
        initRxJavaVersion(getRxJavaVersion(options))
    }

    // 列出处理器支持的注解。
    override fun getSupportedAnnotationTypes(): Set<String> {
        return LinkedHashSet<String>().apply {
            add(Param::class.java.canonicalName)
            add(Parser::class.java.canonicalName)
            add(Converter::class.java.canonicalName)
            add(Domain::class.java.canonicalName)
            add(DefaultDomain::class.java.canonicalName)
            add(OkClient::class.java.canonicalName)
        }
    }

    // 声明编译器可接受的配置项。
    override fun getSupportedOptions(): MutableSet<String> {
        return mutableSetOf(
            rxhttp_rxjava, rxhttp_package,
            rxhttp_incremental, rxhttp_debug, rxhttp_android_platform
        ).apply {
            // 增量模式下声明处理器依赖关系。
            if (incremental)
                add("org.gradle.annotation.processing.aggregating")
        }
    }

    // 选择生成代码使用的RxJava版本。
    open fun getRxJavaVersion(map: Map<String, String>) = map[rxhttp_rxjava]

    // 判断是否生成Android相关代码。
    open fun isAndroidPlatform() = true

    // 声明处理器支持的Java源码版本。
    override fun getSupportedSourceVersion(): SourceVersion = SourceVersion.latestSupported()

    // 收集本轮注解并生成对应的调用入口。
    override fun process(annotations: Set<TypeElement>, roundEnv: RoundEnvironment): Boolean {
        // 调试模式下输出处理信息。
        if (debug) {
            val log = """
                process isOver = ${roundEnv.processingOver()}     
                processed = $processed                
                rootElements.size = ${roundEnv.rootElements.size}
                annotations = $annotations  
            """.trimIndent()
            logger.printMessage(Diagnostic.Kind.WARNING, log)
        }
        // 无注解或已处理时避免重复生成。
        if (annotations.isEmpty() || processed) return true
        ClassHelper(isAndroidPlatform() && androidPlatform).generatorStaticClass(filer)
        try {
            // 先收集自定义声明，再统一生成依赖这些符号的请求入口。
            val rxHttpWrapper = RxHttpWrapper(logger)

            val paramsVisitor = ParamsVisitor(logger).apply {
                roundEnv.getElementsAnnotatedWith(Param::class.java).forEach {
                    val typeElement = it as TypeElement
                    add(typeElement, types)
                    rxHttpWrapper.add(typeElement)
                }
            }

            val parserVisitor = ParserVisitor(logger).apply {
                roundEnv.getElementsAnnotatedWith(Parser::class.java).forEach {
                    val typeElement = it as TypeElement
                    add(typeElement, types)
                }
            }

            val converterVisitor = ConverterVisitor(types, logger).apply {
                roundEnv.getElementsAnnotatedWith(Converter::class.java).forEach {
                    val variableElement = it as VariableElement
                    add(variableElement)
                    rxHttpWrapper.addConverter(variableElement)
                }
            }

            val okClientVisitor = OkClientVisitor(types, logger).apply {
                roundEnv.getElementsAnnotatedWith(OkClient::class.java).forEach {
                    val variableElement = it as VariableElement
                    add(variableElement)
                    rxHttpWrapper.addOkClient(variableElement)
                }
            }

            val domainVisitor = DomainVisitor(types, logger).apply {
                roundEnv.getElementsAnnotatedWith(Domain::class.java).forEach {
                    val variableElement = it as VariableElement
                    add(variableElement)
                    rxHttpWrapper.addDomain(variableElement)
                }
            }

            val defaultDomainVisitor = DefaultDomainVisitor(types, logger).apply {
                set(roundEnv.getElementsAnnotatedWith(DefaultDomain::class.java))
            }

            //Generate RxHttp.java
            RxHttpGenerator().apply {
                this.paramsVisitor = paramsVisitor
                this.converterVisitor = converterVisitor
                this.domainVisitor = domainVisitor
                this.defaultDomainVisitor = defaultDomainVisitor
                this.okClientVisitor = okClientVisitor
            }.generateCode(filer)

            //Generate BaseRxHttp.java
            BaseRxHttpGenerator(isAndroidPlatform() && androidPlatform, parserVisitor).generateCode(filer)

            // 生成 RxHttp 封装类
            rxHttpWrapper.generateRxWrapper(filer)
            processed = true
        } catch (e: Throwable) {
            e.printStackTrace()
            logger.printMessage(Diagnostic.Kind.ERROR, e.message)
        }
        return true
    }
}