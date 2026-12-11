package com.rxhttp.compiler

import com.rxhttp.compiler.javac.BaseRxHttpGenerator
import com.rxhttp.compiler.javac.ClassHelper
import com.rxhttp.compiler.javac.ConverterVisitor
import com.rxhttp.compiler.javac.DefaultDomainVisitor
import com.rxhttp.compiler.javac.DomainVisitor
import com.rxhttp.compiler.javac.KtorClientVisitor
import com.rxhttp.compiler.javac.ParamsVisitor
import com.rxhttp.compiler.javac.RxHttpGenerator
import com.rxhttp.compiler.javac.RxHttpWrapper
import rxhttp.wrapper.annotation.Converter
import rxhttp.wrapper.annotation.DefaultDomain
import rxhttp.wrapper.annotation.Domain
import rxhttp.wrapper.annotation.KtorClient
import rxhttp.wrapper.annotation.Param
import javax.annotation.processing.AbstractProcessor
import javax.annotation.processing.Filer
import javax.annotation.processing.Messager
import javax.annotation.processing.ProcessingEnvironment
import javax.annotation.processing.RoundEnvironment
import javax.lang.model.SourceVersion
import javax.lang.model.element.TypeElement
import javax.lang.model.element.VariableElement
import javax.lang.model.util.Types
import javax.tools.Diagnostic


/**
 * User: ljx
 * Date: 2019/3/21
 * Time: 20:36
 */
class JavacProcessor : AbstractProcessor() {

    private lateinit var types: Types
    private lateinit var logger: Messager
    private lateinit var filer: Filer
    private var debug = false
    private var processed = false
    private var incremental = true
    private var androidPlatform = true
    private var outputPackage = defaultPackageName

    @Synchronized
    override fun init(processingEnvironment: ProcessingEnvironment) {
        super.init(processingEnvironment)
        types = processingEnvironment.typeUtils
        logger = processingEnvironment.messager
        filer = processingEnvironment.filer
        val options = processingEnvironment.options
        outputPackage = options[rxhttp_package] ?: defaultPackageName
        incremental = (options[rxhttp_incremental] ?: "true").toBoolean()
        debug = options[rxhttp_debug].toBoolean()
        androidPlatform = options[rxhttp_android_platform]?.toBoolean()
            ?: (processingEnvironment.elementUtils.getTypeElement("android.content.Context") != null)
    }

    override fun getSupportedAnnotationTypes(): Set<String> {
        return setOf("*")
    }

    override fun getSupportedOptions(): MutableSet<String> {
        return mutableSetOf(
            rxhttp_package,
            rxhttp_incremental, rxhttp_debug, rxhttp_android_platform
        ).apply {
            if (incremental)
                add("org.gradle.annotation.processing.aggregating")
        }
    }

    override fun getSupportedSourceVersion(): SourceVersion = SourceVersion.latestSupported()

    override fun process(annotations: Set<TypeElement>, roundEnv: RoundEnvironment): Boolean {
        if (debug) {
            val log = """
                process isOver = ${roundEnv.processingOver()}     
                processed = $processed                
                rootElements.size = ${roundEnv.rootElements.size}
                annotations = $annotations  
            """.trimIndent()
            logger.printMessage(Diagnostic.Kind.WARNING, log)
        }
        if (processed || roundEnv.processingOver() || roundEnv.rootElements.isEmpty()) return false
        rxHttpPackage = outputPackage
        commonSources = false
        ClassHelper(androidPlatform).generatorStaticClass(filer)
        try {
            val rxHttpWrapper = RxHttpWrapper(logger)

            val paramsVisitor = ParamsVisitor(logger).apply {
                roundEnv.getElementsAnnotatedWith(Param::class.java).forEach {
                    val typeElement = it as TypeElement
                    add(typeElement, types)
                    rxHttpWrapper.add(typeElement)
                }
            }

            val converterVisitor = ConverterVisitor(types, logger).apply {
                roundEnv.getElementsAnnotatedWith(Converter::class.java).forEach {
                    val variableElement = it as VariableElement
                    add(variableElement)
                    rxHttpWrapper.addConverter(variableElement)
                }
            }

            val ktorClientVisitor = KtorClientVisitor(types, logger).apply {
                roundEnv.getElementsAnnotatedWith(KtorClient::class.java).forEach {
                    val variableElement = it as VariableElement
                    add(variableElement)
                    rxHttpWrapper.addKtorClient(variableElement)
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
                this.ktorClientVisitor = ktorClientVisitor
            }.generateCode(filer)

            //Generate BaseRxHttp.java
            BaseRxHttpGenerator().generateCode(filer)

            // 生成 RxHttp 封装类
            rxHttpWrapper.generateRxWrapper(filer)
            processed = true
        } catch (e: Throwable) {
            e.printStackTrace()
            logger.printMessage(Diagnostic.Kind.ERROR, e.message)
        }
        return false
    }
}
