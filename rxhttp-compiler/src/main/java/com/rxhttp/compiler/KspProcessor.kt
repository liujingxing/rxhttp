package com.rxhttp.compiler

import com.google.devtools.ksp.KspExperimental
import com.google.devtools.ksp.processing.Resolver
import com.google.devtools.ksp.processing.SymbolProcessor
import com.google.devtools.ksp.processing.SymbolProcessorEnvironment
import com.google.devtools.ksp.processing.SymbolProcessorProvider
import com.google.devtools.ksp.symbol.KSAnnotated
import com.google.devtools.ksp.symbol.KSClassDeclaration
import com.google.devtools.ksp.symbol.KSPropertyDeclaration
import com.rxhttp.compiler.common.versionCompare
import com.rxhttp.compiler.ksp.BaseRxHttpGenerator
import com.rxhttp.compiler.ksp.ClassHelper
import com.rxhttp.compiler.ksp.ConverterVisitor
import com.rxhttp.compiler.ksp.DefaultDomainVisitor
import com.rxhttp.compiler.ksp.DomainVisitor
import com.rxhttp.compiler.ksp.KClassHelper
import com.rxhttp.compiler.ksp.OkClientVisitor
import com.rxhttp.compiler.ksp.ParamsVisitor
import com.rxhttp.compiler.ksp.ParserVisitor
import com.rxhttp.compiler.ksp.RxHttpGenerator
import com.rxhttp.compiler.ksp.RxHttpWrapper
import rxhttp.wrapper.annotation.Converter
import rxhttp.wrapper.annotation.DefaultDomain
import rxhttp.wrapper.annotation.Domain
import rxhttp.wrapper.annotation.OkClient
import rxhttp.wrapper.annotation.Param
import rxhttp.wrapper.annotation.Parser

/**
 * User: ljx
 * Date: 2021/10/8
 * Time: 16:31
 */
class KspProcessor(private val env: SymbolProcessorEnvironment) : SymbolProcessor {

    private var processed: Boolean = false
    private var androidPlatform = true

    // 收集本轮注解并生成对应的调用入口。
    @KspExperimental
    override fun process(resolver: Resolver): List<KSAnnotated> {
        val logger = env.logger
        val options = env.options
        val codeGenerator = env.codeGenerator
        isKps2 = env.kspVersion.toString().versionCompare("2.0.0") >= 0

        val debug = options[rxhttp_debug].toBoolean()
        // 调试模式下输出处理信息。
        if (debug) {
            logger.warn(
                "LJX process getAllFiles.size=${resolver.getAllFiles().toList().size} " +
                        "newFiles.size=${resolver.getNewFiles().toList().size}"
            )
        }
        androidPlatform = (options[rxhttp_android_platform] ?: "true").toBoolean()
        // 每轮编译只生成一次代码。
        if (processed) return emptyList()
        processed = true

        rxHttpPackage = options[rxhttp_package] ?: defaultPackageName
        initRxJavaVersion(options[rxhttp_rxjava])

        ClassHelper().generatorStaticClass(codeGenerator)
        KClassHelper(androidPlatform).generatorStaticClass(codeGenerator)

        // 没有源文件时跳过生成。
        if (resolver.getAllFiles().toList().isEmpty()) {
            return emptyList()
        }

        val rxHttpWrapper = RxHttpWrapper(logger)

        val domainVisitor = DomainVisitor(resolver, logger)
        resolver.getSymbolsWithAnnotation(Domain::class.java.name).forEach {
            // 从属性声明中读取注解配置。
            if (it is KSPropertyDeclaration) {
                it.accept(domainVisitor, Unit)
                rxHttpWrapper.addDomain(it)
            }
        }

        val defaultDomainVisitor = DefaultDomainVisitor(resolver, logger)
        resolver.getSymbolsWithAnnotation(DefaultDomain::class.java.name).forEach {
            // 从属性声明中读取注解配置。
            if (it is KSPropertyDeclaration) {
                it.accept(defaultDomainVisitor, Unit)
            }
        }

        val okClientVisitor = OkClientVisitor(resolver, logger)
        resolver.getSymbolsWithAnnotation(OkClient::class.java.name).forEach {
            // 从属性声明中读取注解配置。
            if (it is KSPropertyDeclaration) {
                it.accept(okClientVisitor, Unit)
                rxHttpWrapper.addOkClient(it)
            }
        }

        val converterVisitor = ConverterVisitor(resolver, logger)
        resolver.getSymbolsWithAnnotation(Converter::class.java.name).forEach {
            // 从属性声明中读取注解配置。
            if (it is KSPropertyDeclaration) {
                it.accept(converterVisitor, Unit)
                rxHttpWrapper.addConverter(it)
            }
        }

        val parserVisitor = ParserVisitor(resolver, logger)
        resolver.getSymbolsWithAnnotation(Parser::class.java.name).forEach {
            // 仅从类声明收集自定义解析器。
            if (it is KSClassDeclaration) {
                it.accept(parserVisitor, Unit)
            }
        }

        val paramsVisitor = ParamsVisitor(logger, resolver)
        resolver.getSymbolsWithAnnotation(Param::class.java.name).forEach {
            // 仅从类声明收集自定义请求参数。
            if (it is KSClassDeclaration) {
                it.accept(paramsVisitor, Unit)
                rxHttpWrapper.add(it)
            }
        }
        rxHttpWrapper.generateRxWrapper(codeGenerator)

        //取第一个源文件做为输出文件的关联文件(如果有使用注解，则忽略该变量)
        //以修复https://github.com/liujingxing/rxhttp/issues/489提到的bug
        val defaultKsFile = resolver.getAllFiles().firstOrNull()

        RxHttpGenerator(logger, defaultKsFile).apply {
            this.paramsVisitor = paramsVisitor
            this.domainVisitor = domainVisitor
            this.okClientVisitor = okClientVisitor
            this.converterVisitor = converterVisitor
            this.defaultDomainVisitor = defaultDomainVisitor
        }.generateCode(codeGenerator)

        BaseRxHttpGenerator(logger, androidPlatform, defaultKsFile, parserVisitor)
            .generateCode(codeGenerator)
        return emptyList()
    }
}

class KspProvider : SymbolProcessorProvider {
    // 为当前符号处理环境创建处理器。
    override fun create(environment: SymbolProcessorEnvironment) = KspProcessor(environment)
}