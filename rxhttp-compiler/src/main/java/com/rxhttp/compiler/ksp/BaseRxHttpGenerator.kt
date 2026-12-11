package com.rxhttp.compiler.ksp

import com.google.devtools.ksp.KspExperimental
import com.google.devtools.ksp.processing.CodeGenerator
import com.google.devtools.ksp.symbol.KSFile
import com.rxhttp.compiler.rxHttpPackage
import com.squareup.kotlinpoet.ClassName
import com.squareup.kotlinpoet.FileSpec
import com.squareup.kotlinpoet.KModifier
import com.squareup.kotlinpoet.TypeSpec
import com.squareup.kotlinpoet.ksp.writeTo
import java.io.IOException

class BaseRxHttpGenerator(
    private val defaultKsFile: KSFile?,
    private val parserVisitor: ParserVisitor,
) {
    //生成BaseRxHttp类
    @KspExperimental
    @Throws(IOException::class)
    fun generateCode(codeGenerator: CodeGenerator) {
        val parserWrappers = parserVisitor.generateExtensions(codeGenerator, defaultKsFile)

        val fileName = "BaseRxHttp"
        val typeSpecBuilder = TypeSpec.classBuilder(fileName)

        if (parserWrappers.isNotEmpty()) {
            typeSpecBuilder.addType(TypeSpec.companionObjectBuilder().addFunctions(parserWrappers).build())
        }

        typeSpecBuilder
            .addModifiers(KModifier.ABSTRACT)
            .addSuperinterface(ClassName("rxhttp.wrapper", "ITag"))
            .addSuperinterface(ClassName("rxhttp.wrapper", "CallFactory"))
            .addKdoc(
                """
                User: ljx
                Date: 2020/4/11
                Time: 18:15
            """.trimIndent()
            )

        val kSFiles = mutableListOf<KSFile>()
        kSFiles.addAll(parserVisitor.originatingKSFiles)
        if (kSFiles.isEmpty()) {
            defaultKsFile?.let { kSFiles.add(it) }
        }

        FileSpec.builder(rxHttpPackage, fileName)
            .addType(typeSpecBuilder.build())
            .indent("    ")
            .build()
            .writeTo(codeGenerator, true, kSFiles)
    }
}
