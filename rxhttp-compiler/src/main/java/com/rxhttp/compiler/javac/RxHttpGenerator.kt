package com.rxhttp.compiler.javac

import com.rxhttp.compiler.RxHttp
import com.rxhttp.compiler.rxHttpPackage
import com.rxhttp.compiler.rxhttpClass
import com.squareup.javapoet.AnnotationSpec
import com.squareup.javapoet.ArrayTypeName
import com.squareup.javapoet.ClassName
import com.squareup.javapoet.CodeBlock
import com.squareup.javapoet.FieldSpec
import com.squareup.javapoet.JavaFile
import com.squareup.javapoet.MethodSpec
import com.squareup.javapoet.ParameterSpec
import com.squareup.javapoet.TypeName
import com.squareup.javapoet.TypeSpec
import com.squareup.javapoet.TypeVariableName
import com.squareup.javapoet.WildcardTypeName
import org.jetbrains.annotations.NotNull
import java.io.IOException
import javax.annotation.processing.Filer
import javax.lang.model.element.Modifier
import kotlin.String

class RxHttpGenerator {
    var paramsVisitor: ParamsVisitor? = null
    var domainVisitor: DomainVisitor? = null
    var converterVisitor: ConverterVisitor? = null
    var ktorClientVisitor: KtorClientVisitor? = null
    var defaultDomainVisitor: DefaultDomainVisitor? = null

    //生成RxHttp类
    @Throws(IOException::class)
    fun generateCode(filer: Filer) {

        val p = TypeVariableName.get("P")
        val r = TypeVariableName.get("R")
        val paramClassName = ClassName.get("rxhttp.wrapper.param", "Param")
        val typeVariableP = TypeVariableName.get("P", paramClassName.parameterizedBy(p))      //泛型P
        val typeVariableR = TypeVariableName.get("R", rxhttpClass.parameterizedBy(p, r))     //泛型R

        val httpClient = ClassName.get("io.ktor.client", "HttpClient")
        val requestName = ClassName.get("io.ktor.client.request", "HttpRequestBuilder")
        val callName = ClassName.get("rxhttp.wrapper.http", "RxHttpCall")
        val headerName = ClassName.get("io.ktor.http", "Headers")
        val headerBuilderName = headerName.peerClass("HeadersBuilder")
        val rxHttpPluginsName = ClassName.get("rxhttp", "RxHttpPlugins")
        val converterName = ClassName.get("rxhttp.wrapper.callback", "IConverter")
        val cacheModeName = ClassName.get("rxhttp.wrapper.cache", "CacheMode")
        val cacheStrategyName = cacheModeName.peerClass("CacheStrategy")
        val jvmClassMapping = ClassName.get("kotlin.jvm", "JvmClassMappingKt")
        val kClassType = ClassName.get("kotlin.reflect", "KClass")

        val t = TypeVariableName.get("T")
        val wildcard = TypeVariableName.get("?")
        val className = ClassName.get(Class::class.java)
        val superT = WildcardTypeName.supertypeOf(t)
        val classSuperTName = className.parameterizedBy(superT)

        val list = ClassName.get(List::class.java)
        val map = ClassName.get(Map::class.java)
        val string = TypeName.get(String::class.java)
        val listName = list.parameterizedBy(wildcard)
        val mapName = map.parameterizedBy(string, wildcard)
        val mapStringName = map.parameterizedBy(string, string)

        val methodList = ArrayList<MethodSpec>() //方法集合

        MethodSpec.constructorBuilder()
            .addParameter(typeVariableP, "param")
            .addStatement("this.param = param")
            .build()
            .apply { methodList.add(this) }

        MethodSpec.methodBuilder("getParam")
            .addModifiers(Modifier.PUBLIC)
            .addStatement("return param")
            .returns(typeVariableP)
            .build()
            .apply { methodList.add(this) }


        MethodSpec.methodBuilder("setParam")
            .addModifiers(Modifier.PUBLIC)
            .addParameter(typeVariableP, "param")
            .addStatement("this.param = param")
            .addStatement("return self()")
            .returns(typeVariableR)
            .build()
            .apply { methodList.add(this) }

        MethodSpec.methodBuilder("connectTimeout")
            .addModifiers(Modifier.PUBLIC)
            .addParameter(TypeName.LONG, "connectTimeout")
            .addStatement("param.setConnectTimeoutMillis(connectTimeout)")
            .addStatement("return self()")
            .returns(typeVariableR)
            .build()
            .apply { methodList.add(this) }

        MethodSpec.methodBuilder("readTimeout")
            .addModifiers(Modifier.PUBLIC)
            .addParameter(TypeName.LONG, "readTimeout")
            .addStatement("param.setReadTimeoutMillis(readTimeout)")
            .addStatement("return self()")
            .returns(typeVariableR)
            .build()
            .apply { methodList.add(this) }

        MethodSpec.methodBuilder("writeTimeout")
            .addModifiers(Modifier.PUBLIC)
            .addParameter(TypeName.LONG, "writeTimeout")
            .addAnnotation(java.lang.Deprecated::class.java)
            .addStatement("throw new UnsupportedOperationException(\$S)", "Configure the write timeout on the Ktor engine.")
            .returns(typeVariableR)
            .build()
            .apply { methodList.add(this) }

        MethodSpec.methodBuilder("requestTimeout")
            .addModifiers(Modifier.PUBLIC)
            .addParameter(TypeName.LONG, "requestTimeout")
            .addStatement("param.setRequestTimeoutMillis(requestTimeout)")
            .addStatement("return self()")
            .returns(typeVariableR)
            .build()
            .apply { methodList.add(this) }

        val methodMap = LinkedHashMap<String, String>()
        methodMap["get"] = "RxHttpNoBodyParam"
        methodMap["head"] = "RxHttpNoBodyParam"
        methodMap["postBody"] = "RxHttpBodyParam"
        methodMap["putBody"] = "RxHttpBodyParam"
        methodMap["patchBody"] = "RxHttpBodyParam"
        methodMap["deleteBody"] = "RxHttpBodyParam"
        methodMap["postForm"] = "RxHttpFormParam"
        methodMap["putForm"] = "RxHttpFormParam"
        methodMap["patchForm"] = "RxHttpFormParam"
        methodMap["deleteForm"] = "RxHttpFormParam"
        methodMap["postJson"] = "RxHttpJsonParam"
        methodMap["putJson"] = "RxHttpJsonParam"
        methodMap["patchJson"] = "RxHttpJsonParam"
        methodMap["deleteJson"] = "RxHttpJsonParam"
        methodMap["postJsonArray"] = "RxHttpJsonArrayParam"
        methodMap["putJsonArray"] = "RxHttpJsonArrayParam"
        methodMap["patchJsonArray"] = "RxHttpJsonArrayParam"
        methodMap["deleteJsonArray"] = "RxHttpJsonArrayParam"

        val codeBlock = CodeBlock.builder()
            .add(
                """
                    For example:
                                                             
                    ```                                                  
                    RxHttp.get("/service/%d/...", 1)  
                        .addQuery("size", 20)
                        ...
                    ```
                     url = /service/1/...?size=20
                """.trimIndent()
            )
            .build()

        methodMap.forEach { (key, value) ->
            val methodBuilder = MethodSpec.methodBuilder(key)
            if (key == "get") {
                methodBuilder.addJavadoc(codeBlock)
            }
            methodBuilder
                .addModifiers(Modifier.PUBLIC, Modifier.STATIC)
                .addParameter(string, "url")
                .addParameter(ArrayTypeName.of(TypeName.OBJECT), "formatArgs")
                .varargs()
                .addStatement(
                    "return new $value(\$T.${key}(format(url, formatArgs)))",
                    paramClassName,
                )
                .returns(rxhttpClass.peerClass(value))
                .build()
                .apply { methodList.add(this) }
        }

        paramsVisitor?.apply {
            methodList.addAll(getMethodList(filer))
        }

        MethodSpec.methodBuilder("setUrl")
            .addModifiers(Modifier.PUBLIC)
            .addParameter(string, "url")
            .addStatement("param.setUrl(url)")
            .addStatement("return self()")
            .returns(typeVariableR)
            .build()
            .apply { methodList.add(this) }

        MethodSpec.methodBuilder("addPath")
            .addModifiers(Modifier.PUBLIC)
            .addJavadoc(
                """
                For example:
                                                         
                ```                                                  
                RxHttp.get("/service/{page}/...")  
                    .addPath("page", 1)
                    ...
                ```
                url = /service/1/...
                """.trimIndent()
            )
            .addParameter(string, "name")
            .addParameter(TypeName.OBJECT, "value")
            .addStatement("param.addPath(name, value)")
            .addStatement("return self()")
            .returns(typeVariableR)
            .build()
            .apply { methodList.add(this) }

        MethodSpec.methodBuilder("addEncodedPath")
            .addModifiers(Modifier.PUBLIC)
            .addParameter(string, "name")
            .addParameter(TypeName.OBJECT, "value")
            .addStatement("param.addEncodedPath(name, value)")
            .addStatement("return self()")
            .returns(typeVariableR)
            .build()
            .apply { methodList.add(this) }

        MethodSpec.methodBuilder("setQuery")
            .addModifiers(Modifier.PUBLIC)
            .addParameter(string, "key")
            .addParameter(TypeName.OBJECT, "value")
            .addStatement("param.setQuery(key, value)")
            .addStatement("return self()")
            .returns(typeVariableR)
            .build()
            .apply { methodList.add(this) }

        MethodSpec.methodBuilder("setQuery")
            .addModifiers(Modifier.PUBLIC)
            .addParameter(string, "key")
            .addParameter(TypeName.OBJECT, "value")
            .addParameter(TypeName.BOOLEAN, "add")
            .addStatement("if (add) param.setQuery(key, value)")
            .addStatement("return self()")
            .returns(typeVariableR)
            .build()
            .apply { methodList.add(this) }

        MethodSpec.methodBuilder("setEncodedQuery")
            .addModifiers(Modifier.PUBLIC)
            .addParameter(string, "key")
            .addParameter(TypeName.OBJECT, "value")
            .addStatement("param.setEncodedQuery(key, value)")
            .addStatement("return self()")
            .returns(typeVariableR)
            .build()
            .apply { methodList.add(this) }

        MethodSpec.methodBuilder("setEncodedQuery")
            .addModifiers(Modifier.PUBLIC)
            .addParameter(string, "key")
            .addParameter(TypeName.OBJECT, "value")
            .addParameter(TypeName.BOOLEAN, "add")
            .addStatement("if (add) param.setEncodedQuery(key, value)")
            .addStatement("return self()")
            .returns(typeVariableR)
            .build()
            .apply { methodList.add(this) }


        MethodSpec.methodBuilder("removeAllQuery")
            .addModifiers(Modifier.PUBLIC)
            .addParameter(string, "key")
            .addStatement("param.removeAllQuery(key)")
            .addStatement("return self()")
            .returns(typeVariableR)
            .build()
            .apply { methodList.add(this) }

        MethodSpec.methodBuilder("addQuery")
            .addModifiers(Modifier.PUBLIC)
            .addParameter(string, "key")
            .addStatement("param.addQuery(key, null)")
            .addStatement("return self()")
            .returns(typeVariableR)
            .build()
            .apply { methodList.add(this) }

        MethodSpec.methodBuilder("addEncodedQuery")
            .addModifiers(Modifier.PUBLIC)
            .addParameter(string, "key")
            .addStatement("param.addEncodedQuery(key, null)")
            .addStatement("return self()")
            .returns(typeVariableR)
            .build()
            .apply { methodList.add(this) }

        MethodSpec.methodBuilder("addQuery")
            .addModifiers(Modifier.PUBLIC)
            .addParameter(string, "key")
            .addParameter(TypeName.OBJECT, "value")
            .addStatement("param.addQuery(key, value)")
            .addStatement("return self()")
            .returns(typeVariableR)
            .build()
            .apply { methodList.add(this) }

        MethodSpec.methodBuilder("addQuery")
            .addModifiers(Modifier.PUBLIC)
            .addParameter(string, "key")
            .addParameter(TypeName.OBJECT, "value")
            .addParameter(TypeName.BOOLEAN, "add")
            .addStatement("if (add) param.addQuery(key, value)")
            .addStatement("return self()")
            .returns(typeVariableR)
            .build()
            .apply { methodList.add(this) }

        MethodSpec.methodBuilder("addEncodedQuery")
            .addModifiers(Modifier.PUBLIC)
            .addParameter(string, "key")
            .addParameter(TypeName.OBJECT, "value")
            .addStatement("param.addEncodedQuery(key, value)")
            .addStatement("return self()")
            .returns(typeVariableR)
            .build()
            .apply { methodList.add(this) }

        MethodSpec.methodBuilder("addEncodedQuery")
            .addModifiers(Modifier.PUBLIC)
            .addParameter(string, "key")
            .addParameter(TypeName.OBJECT, "value")
            .addParameter(TypeName.BOOLEAN, "add")
            .addStatement("if (add) param.addEncodedQuery(key, value)")
            .addStatement("return self()")
            .returns(typeVariableR)
            .build()
            .apply { methodList.add(this) }

        MethodSpec.methodBuilder("addAllQuery")
            .addModifiers(Modifier.PUBLIC)
            .addParameter(string, "key")
            .addParameter(listName, "list")
            .addStatement("param.addAllQuery(key, list)")
            .addStatement("return self()")
            .returns(typeVariableR)
            .build()
            .apply { methodList.add(this) }

        MethodSpec.methodBuilder("addAllEncodedQuery")
            .addModifiers(Modifier.PUBLIC)
            .addParameter(string, "key")
            .addParameter(listName, "list")
            .addStatement("param.addAllEncodedQuery(key, list)")
            .addStatement("return self()")
            .returns(typeVariableR)
            .build()
            .apply { methodList.add(this) }

        MethodSpec.methodBuilder("addAllQuery")
            .addModifiers(Modifier.PUBLIC)
            .addParameter(mapName, "map")
            .addStatement("param.addAllQuery(map)")
            .addStatement("return self()")
            .returns(typeVariableR)
            .build()
            .apply { methodList.add(this) }

        MethodSpec.methodBuilder("addAllEncodedQuery")
            .addModifiers(Modifier.PUBLIC)
            .addParameter(mapName, "map")
            .addStatement("param.addAllEncodedQuery(map)")
            .addStatement("return self()")
            .returns(typeVariableR)
            .build()
            .apply { methodList.add(this) }

        MethodSpec.methodBuilder("addHeader")
            .addModifiers(Modifier.PUBLIC)
            .addParameter(string, "line")
            .addStatement("param.addHeader(line)")
            .addStatement("return self()")
            .returns(typeVariableR)
            .build()
            .apply { methodList.add(this) }

        MethodSpec.methodBuilder("addHeader")
            .addModifiers(Modifier.PUBLIC)
            .addParameter(string, "line")
            .addParameter(TypeName.BOOLEAN, "add")
            .addStatement("if (add) param.addHeader(line)")
            .addStatement("return self()")
            .returns(typeVariableR)
            .build()
            .apply { methodList.add(this) }

        MethodSpec.methodBuilder("addNonAsciiHeader")
            .addJavadoc("Add a header with the specified name and value. Does validation of header names, allowing non-ASCII values.")
            .addModifiers(Modifier.PUBLIC)
            .addParameter(string, "key")
            .addParameter(string, "value")
            .addStatement("param.addNonAsciiHeader(key,value)")
            .addStatement("return self()")
            .returns(typeVariableR)
            .build()
            .apply { methodList.add(this) }

        MethodSpec.methodBuilder("setNonAsciiHeader")
            .addJavadoc("Set a header with the specified name and value. Does validation of header names, allowing non-ASCII values.")
            .addModifiers(Modifier.PUBLIC)
            .addParameter(string, "key")
            .addParameter(string, "value")
            .addStatement("param.setNonAsciiHeader(key,value)")
            .addStatement("return self()")
            .returns(typeVariableR)
            .build()
            .apply { methodList.add(this) }

        MethodSpec.methodBuilder("addHeader")
            .addModifiers(Modifier.PUBLIC)
            .addParameter(string, "key")
            .addParameter(string, "value")
            .addStatement("param.addHeader(key,value)")
            .addStatement("return self()")
            .returns(typeVariableR)
            .build()
            .apply { methodList.add(this) }

        MethodSpec.methodBuilder("addHeader")
            .addModifiers(Modifier.PUBLIC)
            .addParameter(string, "key")
            .addParameter(string, "value")
            .addParameter(TypeName.BOOLEAN, "add")
            .addStatement("if (add) param.addHeader(key, value)")
            .addStatement("return self()")
            .returns(typeVariableR)
            .build()
            .apply { methodList.add(this) }

        MethodSpec.methodBuilder("addAllHeader")
            .addModifiers(Modifier.PUBLIC)
            .addParameter(mapStringName, "headers")
            .addStatement("param.addAllHeader(headers)")
            .addStatement("return self()")
            .returns(typeVariableR)
            .build()
            .apply { methodList.add(this) }

        MethodSpec.methodBuilder("addAllHeader")
            .addModifiers(Modifier.PUBLIC)
            .addParameter(headerName, "headers")
            .addStatement("param.addAllHeader(headers)")
            .addStatement("return self()")
            .returns(typeVariableR)
            .build()
            .apply { methodList.add(this) }

        MethodSpec.methodBuilder("setHeader")
            .addModifiers(Modifier.PUBLIC)
            .addParameter(string, "key")
            .addParameter(string, "value")
            .addStatement("param.setHeader(key,value)")
            .addStatement("return self()")
            .returns(typeVariableR)
            .build()
            .apply { methodList.add(this) }

        MethodSpec.methodBuilder("setAllHeader")
            .addModifiers(Modifier.PUBLIC)
            .addParameter(mapStringName, "headers")
            .addStatement("param.setAllHeader(headers)")
            .addStatement("return self()")
            .returns(typeVariableR)
            .build()
            .apply { methodList.add(this) }

        MethodSpec.methodBuilder("setRangeHeader")
            .addModifiers(Modifier.PUBLIC)
            .addParameter(TypeName.LONG, "startIndex")
            .addStatement("return setRangeHeader(startIndex, -1, false)")
            .returns(typeVariableR)
            .build()
            .apply { methodList.add(this) }

        MethodSpec.methodBuilder("setRangeHeader")
            .addModifiers(Modifier.PUBLIC)
            .addParameter(TypeName.LONG, "startIndex")
            .addParameter(TypeName.LONG, "endIndex")
            .addStatement("return setRangeHeader(startIndex, endIndex, false)")
            .returns(typeVariableR)
            .build()
            .apply { methodList.add(this) }

        MethodSpec.methodBuilder("setRangeHeader")
            .addModifiers(Modifier.PUBLIC)
            .addParameter(TypeName.LONG, "startIndex")
            .addParameter(TypeName.BOOLEAN, "connectLastProgress")
            .addStatement("return setRangeHeader(startIndex, -1, connectLastProgress)")
            .returns(typeVariableR)
            .build()
            .apply { methodList.add(this) }

        MethodSpec.methodBuilder("setRangeHeader")
            .addJavadoc(
                """
                设置断点下载开始/结束位置
                @param startIndex 断点下载开始位置
                @param endIndex 断点下载结束位置，默认为-1，即默认结束位置为文件末尾
                @param connectLastProgress 是否衔接上次的下载进度，该参数仅在带进度断点下载时生效
                """.trimIndent()
            )
            .addModifiers(Modifier.PUBLIC)
            .addParameter(TypeName.LONG, "startIndex")
            .addParameter(TypeName.LONG, "endIndex")
            .addParameter(TypeName.BOOLEAN, "connectLastProgress")
            .addCode(
                $$"""
                param.setRangeHeader(startIndex, endIndex, connectLastProgress);
                return self();
                """.trimIndent()
            )
            .returns(typeVariableR)
            .build()
            .apply { methodList.add(this) }

        MethodSpec.methodBuilder("removeAllHeader")
            .addModifiers(Modifier.PUBLIC)
            .addParameter(string, "key")
            .addStatement("param.removeAllHeader(key)")
            .addStatement("return self()")
            .returns(typeVariableR)
            .build()
            .apply { methodList.add(this) }

        MethodSpec.methodBuilder("setHeadersBuilder")
            .addModifiers(Modifier.PUBLIC)
            .addParameter(headerBuilderName, "builder")
            .addStatement("param.setHeadersBuilder(builder)")
            .addStatement("return self()")
            .returns(typeVariableR)
            .build()
            .apply { methodList.add(this) }

        MethodSpec.methodBuilder("setAssemblyEnabled")
            .addJavadoc(
                """
                设置单个接口是否需要添加公共参数,
                即是否回调{@link RxHttpPlugins#setOnParamAssembly(rxhttp.wrapper.callback.Consumer)}方法设置的接口, 默认为true
                """.trimIndent()
            )
            .addModifiers(Modifier.PUBLIC)
            .addParameter(TypeName.BOOLEAN, "enabled")
            .addStatement("param.setAssemblyEnabled(enabled)")
            .addStatement("return self()")
            .returns(typeVariableR)
            .build()
            .apply { methodList.add(this) }

        MethodSpec.methodBuilder("setDecoderEnabled")
            .addJavadoc(
                """
                设置单个接口是否需要对Http返回的数据进行解码/解密,
                即是否回调{@link RxHttpPlugins#setResultDecoder(rxhttp.wrapper.callback.Function)}方法设置的接口, 默认为true
                """.trimIndent()
            )
            .addModifiers(Modifier.PUBLIC)
            .addParameter(TypeName.BOOLEAN, "enabled")
            .addStatement("param.setDecoderEnabled(enabled)")
            .addStatement("return self()")
            .returns(typeVariableR)
            .build()
            .apply { methodList.add(this) }

        MethodSpec.methodBuilder("isAssemblyEnabled")
            .addModifiers(Modifier.PUBLIC)
            .addStatement("return param.isAssemblyEnabled()")
            .returns(TypeName.BOOLEAN)
            .build()
            .apply { methodList.add(this) }

        MethodSpec.methodBuilder("getUrl")
            .addModifiers(Modifier.PUBLIC)
            .addStatement("addDefaultDomainIfAbsent()")
            .addStatement("return param.getUrl()")
            .returns(string)
            .build()
            .apply { methodList.add(this) }

        MethodSpec.methodBuilder("getSimpleUrl")
            .addModifiers(Modifier.PUBLIC)
            .addStatement("return param.getSimpleUrl()")
            .returns(string)
            .build()
            .apply { methodList.add(this) }

        MethodSpec.methodBuilder("getHeader")
            .addModifiers(Modifier.PUBLIC)
            .addParameter(string, "key")
            .addStatement("return param.getHeader(key)")
            .returns(string).build()
            .apply { methodList.add(this) }

        MethodSpec.methodBuilder("getHeaders")
            .addModifiers(Modifier.PUBLIC)
            .addStatement("return param.getHeaders()")
            .returns(headerName)
            .build()
            .apply { methodList.add(this) }

        MethodSpec.methodBuilder("getHeadersBuilder")
            .addModifiers(Modifier.PUBLIC)
            .addStatement("return param.getHeadersBuilder()")
            .returns(headerBuilderName).build()
            .apply { methodList.add(this) }

        MethodSpec.methodBuilder("tag")
            .addModifiers(Modifier.PUBLIC)
            .addParameter(TypeName.OBJECT, "tag")
            .addStatement("param.tag(tag)")
            .addStatement("return self()")
            .returns(typeVariableR)
            .build()
            .apply { methodList.add(this) }

        val typeParam = ParameterSpec.builder(classSuperTName, "type")
            .addAnnotation(NotNull::class.java)
            .build()

        MethodSpec.methodBuilder("tag")
            .addAnnotation(NotNull::class.java)
            .addModifiers(Modifier.PUBLIC, Modifier.FINAL)
            .addTypeVariable(t)
            .addParameter(typeParam)
            .addParameter(t, "tag")
            .addStatement("param.tag(\$T.getKotlinClass(type), tag)", jvmClassMapping)
            .addStatement("return self()")
            .returns(typeVariableR)
            .build()
            .apply { methodList.add(this) }

        MethodSpec.methodBuilder("tag")
            .addAnnotation(Override::class.java)
            .addModifiers(Modifier.PUBLIC)
            .addTypeVariable(t)
            .addParameter(kClassType.parameterizedBy(t), "type")
            .addParameter(t, "tag")
            .addStatement("param.tag(type, tag)")
            .addStatement("return self()")
            .returns(typeVariableR)
            .build()
            .apply { methodList.add(this) }

        MethodSpec.methodBuilder("cacheControl")
            .addModifiers(Modifier.PUBLIC)
            .addParameter(string, "cacheControl")
            .addStatement("param.cacheControl(cacheControl)")
            .addStatement("return self()")
            .returns(typeVariableR)
            .build()
            .apply { methodList.add(this) }

        MethodSpec.methodBuilder("cacheControl")
            .addModifiers(Modifier.PUBLIC)
            .addParameter(ClassName.get("io.ktor.http", "CacheControl"), "cacheControl")
            .addStatement("param.cacheControl(cacheControl)")
            .addStatement("return self()")
            .returns(typeVariableR)
            .build()
            .apply { methodList.add(this) }

        MethodSpec.methodBuilder("getCacheStrategy")
            .addModifiers(Modifier.PUBLIC)
            .addStatement("return param.getCacheStrategy()")
            .returns(cacheStrategyName)
            .build()
            .apply { methodList.add(this) }

        MethodSpec.methodBuilder("setCacheKey")
            .addModifiers(Modifier.PUBLIC)
            .addParameter(string, "cacheKey")
            .addStatement("param.setCacheKey(cacheKey)")
            .addStatement("return self()")
            .returns(typeVariableR)
            .build()
            .apply { methodList.add(this) }

        MethodSpec.methodBuilder("setCacheValidTime")
            .addModifiers(Modifier.PUBLIC)
            .addParameter(TypeName.LONG, "cacheValidTime")
            .addStatement("param.setCacheValidTime(cacheValidTime)")
            .addStatement("return self()")
            .returns(typeVariableR)
            .build()
            .apply { methodList.add(this) }

        MethodSpec.methodBuilder("setCacheMode")
            .addModifiers(Modifier.PUBLIC)
            .addParameter(cacheModeName, "cacheMode")
            .addStatement("param.setCacheMode(cacheMode)")
            .addStatement("return self()")
            .returns(typeVariableR)
            .build()
            .apply { methodList.add(this) }

        MethodSpec.methodBuilder("newCall")
            .addAnnotation(Override::class.java)
            .addAnnotation(NotNull::class.java)
            .addModifiers(Modifier.PUBLIC, Modifier.FINAL)
            .addStatement("return \$T.newCall(buildRequest(), getHttpClient())", rxHttpPluginsName)
            .returns(callName)
            .build()
            .apply { methodList.add(this) }

        MethodSpec.methodBuilder("buildRequest")
            .addModifiers(Modifier.PUBLIC, Modifier.FINAL)
            .addCode(
                """
                if (request == null) {
                    doOnStart();
                    request = param.buildRequest();
                }
                return request;
                """.trimIndent()
            )
            .returns(requestName)
            .build()
            .apply { methodList.add(this) }

        MethodSpec.methodBuilder("getHttpClient")
            .addModifiers(Modifier.PUBLIC)
            .addStatement("return client != null ? client : \$T.getHttpClient()", rxHttpPluginsName)
            .returns(httpClient)
            .build()
            .apply { methodList.add(this) }

        MethodSpec.methodBuilder("doOnStart")
            .addModifiers(Modifier.PRIVATE, Modifier.FINAL)
            .addJavadoc("请求开始前内部调用，用于添加默认域名等操作\n")
            .addStatement("if (converter != null) param.setConverter(converter)")
            .addStatement("addDefaultDomainIfAbsent()")
            .build()
            .apply { methodList.add(this) }

        converterVisitor?.apply {
            methodList.addAll(getMethodList())
        }

        MethodSpec.methodBuilder("setConverter")
            .addModifiers(Modifier.PUBLIC)
            .addParameter(converterName, "converter")
            .addCode(
                """
                if (converter == null)
                    throw new IllegalArgumentException("converter can not be null");
                this.converter = converter;
                return self();
                """.trimIndent()
            )
            .returns(typeVariableR)
            .build()
            .apply { methodList.add(this) }

        MethodSpec.methodBuilder("setHttpClient")
            .addModifiers(Modifier.PUBLIC)
            .addParameter(httpClient, "httpClient")
            .addStatement("client = httpClient")
            .addStatement("return self()")
            .returns(typeVariableR)
            .build()
            .apply { methodList.add(this) }

        ktorClientVisitor?.apply {
            methodList.addAll(getMethodList())
        }
        defaultDomainVisitor?.apply {
            methodList.add(getMethod())
        }
        domainVisitor?.apply {
            methodList.addAll(getMethodList())
        }

        MethodSpec.methodBuilder("setDomainIfAbsent")
            .addModifiers(Modifier.PUBLIC)
            .addParameter(string, "domain")
            .addCode(
                """
                String newUrl = addDomainIfAbsent(param.getSimpleUrl(), domain);
                param.setUrl(newUrl);
                return self();
                """.trimIndent()
            )
            .returns(typeVariableR)
            .build()
            .apply { methodList.add(this) }

        //对url添加域名方法
        MethodSpec.methodBuilder("addDomainIfAbsent")
            .addModifiers(Modifier.PRIVATE, Modifier.STATIC)
            .addParameter(string, "url")
            .addParameter(string, "domain")
            .addCode(
                """
                if (url.startsWith("http")) {
                    return url;
                } else if (url.startsWith("/")) {
                    String finalUrl = domain.endsWith("/") ? url.substring(1) : url;
                    return domain + finalUrl;
                } else if (domain.endsWith("/")) {
                    return domain + url;
                } else {
                    return domain + "/" + url;
                }
                """.trimIndent()
            )
            .returns(string)
            .build()
            .apply { methodList.add(this) }

        val suppressWarningsAnnotation = AnnotationSpec.builder(SuppressWarnings::class.java)
            .addMember("value", "\$S", "unchecked")
            .build()

        MethodSpec.methodBuilder("self")
            .addAnnotation(suppressWarningsAnnotation)
            .addModifiers(Modifier.PRIVATE)
            .addStatement("return (R) this")
            .returns(typeVariableR)
            .build()
            .apply { methodList.add(this) }

        MethodSpec.methodBuilder("format")
            .addJavadoc("Returns a formatted string using the specified format string and arguments.")
            .addModifiers(Modifier.PRIVATE, Modifier.STATIC)
            .addParameter(string, "url")
            .addParameter(ArrayTypeName.of(TypeName.OBJECT), "formatArgs")
            .varargs()
            .addStatement("return formatArgs == null || formatArgs.length == 0 ? url : String.format(url, formatArgs)")
            .returns(string)
            .build()
            .apply { methodList.add(this) }

        val converterSpec = FieldSpec.builder(converterName, "converter", Modifier.PROTECTED).build()
        val clientSpec = FieldSpec.builder(httpClient, "client", Modifier.PRIVATE).build()

        val baseRxHttpName = rxhttpClass.peerClass("BaseRxHttp")

        val rxHttpBuilder = TypeSpec.classBuilder(RxHttp)
            .addJavadoc(
                """
                Github
                https://github.com/liujingxing/rxhttp
                https://github.com/liujingxing/rxhttp/wiki/FAQ
                https://github.com/liujingxing/rxhttp/wiki/更新日志
            """.trimIndent()
            )
            .addModifiers(Modifier.PUBLIC)
            .addField(clientSpec)
            .addField(converterSpec)
            .addField(typeVariableP, "param", Modifier.PROTECTED)
            .addField(requestName, "request", Modifier.PUBLIC)
            .superclass(baseRxHttpName)
            .addTypeVariable(typeVariableP)
            .addTypeVariable(typeVariableR)
            .addMethods(methodList)

        // Write file
        JavaFile.builder(rxHttpPackage, rxHttpBuilder.build())
            .skipJavaLangImports(true)
            .indent("    ")
            .build().writeTo(filer)
    }
}
