package com.rxhttp.compiler.ksp

import com.google.devtools.ksp.KspExperimental
import com.google.devtools.ksp.processing.CodeGenerator
import com.google.devtools.ksp.processing.KSPLogger
import com.google.devtools.ksp.symbol.KSFile
import com.rxhttp.compiler.rxHttpPackage
import com.squareup.kotlinpoet.ClassName
import com.squareup.kotlinpoet.FileSpec
import com.squareup.kotlinpoet.FunSpec
import com.squareup.kotlinpoet.KModifier
import com.squareup.kotlinpoet.LIST
import com.squareup.kotlinpoet.STRING
import com.squareup.kotlinpoet.TypeSpec
import com.squareup.kotlinpoet.TypeVariableName
import com.squareup.kotlinpoet.asClassName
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
        val responseName = ClassName("okhttp3", "Response")
        val type = ClassName("java.lang.reflect", "Type")
        val methodList = ArrayList<FunSpec>() //方法集合

        val companionFunList = mutableListOf<FunSpec>()
        parserVisitor.generateExtensions(codeGenerator, companionFunList, defaultKsFile)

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
        if (companionFunList.isNotEmpty()) {
            val companionBuilder = TypeSpec.companionObjectBuilder()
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