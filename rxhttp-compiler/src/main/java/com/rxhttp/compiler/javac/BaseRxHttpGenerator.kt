package com.rxhttp.compiler.javac

import com.rxhttp.compiler.rxHttpPackage
import com.squareup.javapoet.ClassName
import com.squareup.javapoet.JavaFile
import com.squareup.javapoet.MethodSpec
import com.squareup.javapoet.TypeSpec
import com.squareup.javapoet.TypeVariableName
import java.io.IOException
import javax.annotation.processing.Filer
import javax.lang.model.element.Modifier

class BaseRxHttpGenerator(
    private val isAndroidPlatform: Boolean,
    private val parserVisitor: ParserVisitor
) {

    //生成BaseRxHttp类
    @Throws(IOException::class)
    fun generateCode(filer: Filer) {
        val t = TypeVariableName.get("T")
        val className = ClassName.get(Class::class.java)
        val classTName = className.parameterizedBy(t)
        val list = ClassName.get(List::class.java)
        val listTName = list.parameterizedBy(t)

        val parser = ClassName.get("rxhttp.wrapper.parse", "Parser")
        val parserT = parser.parameterizedBy(t)
        val smartParser = parser.peerClass("SmartParser")
        val responseName = ClassName.get("okhttp3", "Response")
        val type = ClassName.get("java.lang.reflect", "Type")
        val parameterizedType = ClassName.get("rxhttp.wrapper.entity", "ParameterizedTypeImpl")
        val methodList = ArrayList<MethodSpec>() //方法集合

        methodList.addAll(parserVisitor.getMethodList(filer))

        MethodSpec.methodBuilder("execute")
            .addModifiers(Modifier.PUBLIC, Modifier.FINAL)
            .addException(IOException::class.java)
            .addStatement("return newCall().execute()")
            .returns(responseName)
            .build()
            .apply { methodList.add(this) }

        MethodSpec.methodBuilder("execute")
            .addModifiers(Modifier.PUBLIC, Modifier.FINAL)
            .addTypeVariable(t)
            .addException(IOException::class.java)
            .addParameter(parserT, "parser")
            .addStatement("return parser.onParse(execute())")
            .returns(t)
            .build()
            .apply { methodList.add(this) }

        MethodSpec.methodBuilder("executeClass")
            .addModifiers(Modifier.PUBLIC, Modifier.FINAL)
            .addTypeVariable(t)
            .addException(IOException::class.java)
            .addParameter(type, "type")
            .addStatement("return execute(\$T.wrap(type))", smartParser)
            .returns(t)
            .build()
            .apply { methodList.add(this) }

        MethodSpec.methodBuilder("executeClass")
            .addModifiers(Modifier.PUBLIC, Modifier.FINAL)
            .addTypeVariable(t)
            .addException(IOException::class.java)
            .addParameter(classTName, "clazz")
            .addStatement("return executeClass((Type) clazz)")
            .returns(t)
            .build()
            .apply { methodList.add(this) }

        MethodSpec.methodBuilder("executeString")
            .addModifiers(Modifier.PUBLIC, Modifier.FINAL)
            .addException(IOException::class.java)
            .addStatement("return executeClass(String.class)")
            .returns(STRING)
            .build()
            .apply { methodList.add(this) }

        MethodSpec.methodBuilder("executeList")
            .addModifiers(Modifier.PUBLIC, Modifier.FINAL)
            .addTypeVariable(t)
            .addException(IOException::class.java)
            .addParameter(classTName, "clazz")
            .addStatement("\$T typeList = \$T.get(List.class, clazz)", type, parameterizedType)
            .addStatement("return executeClass(typeList)")
            .returns(listTName)
            .build()
            .apply { methodList.add(this) }

        val fileName = "BaseRxHttp"
        val typeSpecBuilder = TypeSpec.classBuilder(fileName)
            .addModifiers(Modifier.PUBLIC, Modifier.ABSTRACT)
            .addSuperinterface(ClassName.get("rxhttp.wrapper", "ITag"))
            .addSuperinterface(ClassName.get("rxhttp.wrapper", "CallFactory"))
            .addMethods(methodList)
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