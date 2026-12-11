package com.rxhttp.compiler.javac

import com.rxhttp.compiler.rxHttpPackage
import com.squareup.javapoet.ClassName
import com.squareup.javapoet.JavaFile
import com.squareup.javapoet.TypeSpec
import java.io.IOException
import javax.annotation.processing.Filer
import javax.lang.model.element.Modifier

class BaseRxHttpGenerator {

    //生成BaseRxHttp类
    @Throws(IOException::class)
    fun generateCode(filer: Filer) {
        val fileName = "BaseRxHttp"
        val typeSpecBuilder = TypeSpec.classBuilder(fileName)
            .addModifiers(Modifier.PUBLIC, Modifier.ABSTRACT)
            .addSuperinterface(ClassName.get("rxhttp.wrapper", "ITag"))
            .addSuperinterface(ClassName.get("rxhttp.wrapper", "CallFactory"))
            .addJavadoc(
                """
                User: ljx
                Date: 2020/4/11
                Time: 18:15
            """.trimIndent()
            )

        // Write file
        JavaFile.builder(rxHttpPackage, typeSpecBuilder.build())
            .indent("    ")
            .skipJavaLangImports(true)
            .build().writeTo(filer)
    }
}
