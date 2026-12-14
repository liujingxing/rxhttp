package com.rxhttp.compiler.ksp

import com.google.devtools.ksp.KspExperimental
import com.google.devtools.ksp.processing.CodeGenerator
import com.google.devtools.ksp.processing.KSPLogger
import com.google.devtools.ksp.symbol.KSFile
import com.rxhttp.compiler.getClassPath
import com.rxhttp.compiler.isDependenceRxJava
import com.rxhttp.compiler.rxHttpPackage
import com.rxhttp.compiler.rxhttpKClass
import com.squareup.kotlinpoet.ClassName
import com.squareup.kotlinpoet.CodeBlock
import com.squareup.kotlinpoet.FileSpec
import com.squareup.kotlinpoet.FunSpec
import com.squareup.kotlinpoet.KModifier
import com.squareup.kotlinpoet.LIST
import com.squareup.kotlinpoet.ParameterSpec
import com.squareup.kotlinpoet.STRING
import com.squareup.kotlinpoet.TypeSpec
import com.squareup.kotlinpoet.TypeVariableName
import com.squareup.kotlinpoet.asClassName
import com.squareup.kotlinpoet.jvm.jvmOverloads
import com.squareup.kotlinpoet.jvm.throws
import com.squareup.kotlinpoet.ksp.writeTo
import java.io.IOException

class BaseRxHttpGenerator(
    private val logger: KSPLogger,
    private val isAndroidPlatform: Boolean,
    private val defaultKsFile: KSFile?,
    private val parserVisitor: ParserVisitor,
) {
    //生成BaseRxHttp类
    @KspExperimental
    @Throws(IOException::class)
    fun generateCode(codeGenerator: CodeGenerator) {
        val t = TypeVariableName("T")
        val classTName = Class::class.asClassName().parameterizedBy("T")
        val listTName = LIST.parameterizedBy("T")

        val parser = ClassName("rxhttp.wrapper.parse", "Parser")
        val parserTName = parser.parameterizedBy("T")
        val smartParser = parser.peerClass("SmartParser")
        val streamParser = parser.peerClass("StreamParser")
        val rxJavaPlugins = ClassName.bestGuess(getClassPath("RxJavaPlugins"))
        val logUtil = ClassName("rxhttp.wrapper.utils", "LogUtil")
        val responseName = ClassName("okhttp3", "Response")
        val type = ClassName("java.lang.reflect", "Type")
        val outputStreamFactory = ClassName("rxhttp.wrapper.callback", "OutputStreamFactory")
        val fileOutputStreamFactory = outputStreamFactory.peerClass("FileOutputStreamFactory")
        val uriOutputStreamFactory = outputStreamFactory.peerClass("UriOutputStreamFactory")
        val observableCall = rxhttpKClass.peerClass("ObservableCall")
        val observableCallT = observableCall.parameterizedBy("T")

        val methodList = ArrayList<FunSpec>() //方法集合

        // 启用 RxJava 后才引入响应式 API。
        if (isDependenceRxJava()) {
            FunSpec.builder("toObservable")
                .addTypeVariable(t)
                .addParameter("parser", parserTName)
                .addStatement("return ObservableCall(this, parser)")
                .returns(observableCallT)
                .build()
                .let { methodList.add(it) }

            FunSpec.builder("toObservable")
                .addTypeVariable(t)
                .addParameter("type", type)
                .addStatement("return toObservable(%T.wrap<T>(type))", smartParser)
                .returns(observableCallT)
                .build()
                .let { methodList.add(it) }

            FunSpec.builder("toObservable")
                .addTypeVariable(t)
                .addParameter("clazz", classTName)
                .addStatement("return toObservable(clazz as Type)")
                .returns(observableCallT)
                .build()
                .let { methodList.add(it) }

            FunSpec.builder("toObservableString")
                .addStatement("return toObservable(String::class.java)")
                .returns(observableCall.parameterizedBy("String"))
                .build()
                .let { methodList.add(it) }

            FunSpec.builder("toObservableList")
                .addTypeVariable(t)
                .addParameter("clazz", classTName)
                .addCode("""
                    val typeList = List::class.parameterizedBy(clazz)
                    return toObservable(typeList)
                """.trimIndent())
                .returns(observableCall.parameterizedBy("List<T>"))
                .build()
                .let { methodList.add(it) }

            val appendParam = ParameterSpec.builder("append", Boolean::class)
                .defaultValue("false")
                .build()

            FunSpec.builder("toDownloadObservable")
                .jvmOverloads()
                .addParameter("destPath", String::class)
                .addParameter(appendParam)
                .addStatement(
                    "return toDownloadObservable(%T(destPath), append)",
                    fileOutputStreamFactory
                )
                .returns(observableCall.parameterizedBy("String"))
                .build()
                .let { methodList.add(it) }


            // 仅为Android生成平台相关接口。
            if (isAndroidPlatform) {
                val context = ClassName("android.content", "Context")
                val uri = ClassName("android.net", "Uri")
                FunSpec.builder("toDownloadObservable")
                    .jvmOverloads()
                    .addParameter("context", context)
                    .addParameter("uri", uri)
                    .addParameter(appendParam)
                    .addStatement(
                        "return toDownloadObservable(%T(context, uri), append)",
                        uriOutputStreamFactory
                    )
                    .returns(observableCall.parameterizedBy("Uri"))
                    .build()
                    .let { methodList.add(it) }
            }

            FunSpec.builder("toDownloadObservable")
                .jvmOverloads()
                .addTypeVariable(t)
                .addParameter("osFactory", outputStreamFactory.parameterizedBy("T"))
                .addParameter(appendParam)
                .addCode(
                    """
                if (append) {
                    tag(OutputStreamFactory::class.java, osFactory)
                }
                return toObservable(%T(osFactory))
            """.trimIndent(), streamParser
                )
                .returns(observableCall.parameterizedBy("T"))
                .build()
                .let { methodList.add(it) }
        }

        val companionFunList = mutableListOf<FunSpec>()
        methodList.addAll(parserVisitor.getFunList(codeGenerator, companionFunList, defaultKsFile))

        FunSpec.builder("execute")
            .throws(IOException::class)
            .addStatement("return newCall().execute()")
            .returns(responseName)
            .build()
            .let { methodList.add(it) }

        FunSpec.builder("execute")
            .addTypeVariable(t)
            .throws(IOException::class)
            .addParameter("parser", parserTName)
            .addStatement("return parser.onParse(execute())")
            .returns(t)
            .build()
            .let { methodList.add(it) }

        FunSpec.builder("executeClass")
            .addTypeVariable(t)
            .throws(IOException::class)
            .addParameter("type", type)
            .addStatement("return execute(%T.wrap(type))", smartParser)
            .returns(t)
            .build()
            .let { methodList.add(it) }

        FunSpec.builder("executeClass")
            .addTypeVariable(t)
            .throws(IOException::class)
            .addParameter("clazz", classTName)
            .addStatement("return executeClass(clazz as Type)")
            .returns(t)
            .build()
            .let { methodList.add(it) }

        FunSpec.builder("executeString")
            .throws(IOException::class)
            .addStatement("return executeClass(String::class.java)")
            .returns(STRING)
            .build()
            .let { methodList.add(it) }

        FunSpec.builder("executeList")
            .addTypeVariable(t)
            .throws(IOException::class)
            .addParameter("clazz", classTName)
            .addCode("""
                val typeList = List::class.parameterizedBy(clazz)
                return executeClass(typeList)
            """.trimIndent())
            .returns(listTName)
            .build()
            .let { methodList.add(it) }

        val fileName = "BaseRxHttp"
        val typeSpecBuilder = TypeSpec.classBuilder(fileName)

        // 有静态入口时才需要伴生对象。
        if (isDependenceRxJava() || companionFunList.isNotEmpty()) {
            val companionBuilder = TypeSpec.companionObjectBuilder()
            // 启用 RxJava 后才引入响应式 API。
            if (isDependenceRxJava()) {
                val codeBlock = CodeBlock.of(
                    """
                val errorHandler = %T.getErrorHandler()
                if (errorHandler == null) {
                    /*                                                                     
                     RxJava的一个重要的设计理念是：不吃掉任何一个异常, 即抛出的异常无人处理，便会导致程序崩溃                      
                     这就会导致一个问题，当RxJava“downStream”取消订阅后，“upStream”仍有可能抛出异常，                
                     这时由于已经取消订阅，“downStream”无法处理异常，此时的异常无人处理，便会导致程序崩溃                       
                    */
                    RxJavaPlugins.setErrorHandler { %T.logRxJavaError(it) }
                }
                
            """.trimIndent(), rxJavaPlugins, logUtil
                )
                companionBuilder.addInitializerBlock(codeBlock)
            }
            // 收集非空的伴生方法列表。
            if (companionFunList.isNotEmpty()) {
                companionBuilder.addFunctions(companionFunList)
            }
            typeSpecBuilder.addType(companionBuilder.build())
        }

        typeSpecBuilder
            .addModifiers(KModifier.ABSTRACT)
            .addSuperinterface(ClassName("rxhttp.wrapper", "ITag"))
            .addSuperinterface(ClassName("rxhttp.wrapper", "CallFactory"))
            .addFunctions(methodList)
            .addKdoc(
                """
                User: ljx
                Date: 2020/4/11
                Time: 18:15
            """.trimIndent()
            )

        val kSFiles = mutableListOf<KSFile>()
        kSFiles.addAll(parserVisitor.originatingKSFiles)
        // 没有关联源文件时尝试补入默认源文件。
        if (kSFiles.isEmpty()) {
            defaultKsFile?.let { kSFiles.add(it) }
        }

        FileSpec.builder(rxHttpPackage, fileName)
            .addImport("rxhttp.wrapper.utils", "parameterizedBy")
            .addType(typeSpecBuilder.build())
            .indent("    ")
            .build()
            .writeTo(codeGenerator, true, kSFiles)
    }
}