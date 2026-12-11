package com.rxhttp.compiler.ksp

import com.google.devtools.ksp.KspExperimental
import com.google.devtools.ksp.processing.CodeGenerator
import com.google.devtools.ksp.processing.KSPLogger
import com.google.devtools.ksp.symbol.KSFile
import com.rxhttp.compiler.RxHttp
import com.rxhttp.compiler.commonSources
import com.rxhttp.compiler.rxHttpPackage
import com.rxhttp.compiler.rxhttpKClass
import com.squareup.kotlinpoet.ANY
import com.squareup.kotlinpoet.AnnotationSpec
import com.squareup.kotlinpoet.BOOLEAN
import com.squareup.kotlinpoet.ClassName
import com.squareup.kotlinpoet.FileSpec
import com.squareup.kotlinpoet.FunSpec
import com.squareup.kotlinpoet.KModifier
import com.squareup.kotlinpoet.LIST
import com.squareup.kotlinpoet.LONG
import com.squareup.kotlinpoet.MAP
import com.squareup.kotlinpoet.ParameterSpec
import com.squareup.kotlinpoet.ParameterizedTypeName.Companion.parameterizedBy
import com.squareup.kotlinpoet.PropertySpec
import com.squareup.kotlinpoet.MemberName
import com.squareup.kotlinpoet.STRING
import com.squareup.kotlinpoet.TypeSpec
import com.squareup.kotlinpoet.TypeVariableName
import com.squareup.kotlinpoet.WildcardTypeName
import com.squareup.kotlinpoet.jvm.jvmOverloads
import com.squareup.kotlinpoet.jvm.jvmStatic
import com.squareup.kotlinpoet.ksp.writeTo
import java.io.IOException

class RxHttpGenerator(
    private val logger: KSPLogger,
    private val defaultKsFile: KSFile?
) {

    var paramsVisitor: ParamsVisitor? = null
    var domainVisitor: DomainVisitor? = null
    var converterVisitor: ConverterVisitor? = null
    var ktorClientVisitor: KtorClientVisitor? = null
    var defaultDomainVisitor: DefaultDomainVisitor? = null

    //生成RxHttp类
    @KspExperimental
    @Throws(IOException::class)
    fun generateCode(codeGenerator: CodeGenerator) {

        val paramClassName = ClassName("rxhttp.wrapper.param", "Param")
        val typeVariableP = TypeVariableName("P", paramClassName.parameterizedBy("P"))      //泛型P
        val typeVariableR = TypeVariableName("R", rxhttpKClass.parameterizedBy("P", "R")) //泛型R

        val httpClient = ClassName("io.ktor.client", "HttpClient")
        val requestName = ClassName("io.ktor.client.request", "HttpRequestBuilder")
        val callName = ClassName("rxhttp.wrapper.http", "RxHttpCall")
        val headerName = ClassName("io.ktor.http", "Headers")
        val headerBuilderName = headerName.peerClass("HeadersBuilder")
        val rxHttpPluginsName = ClassName("rxhttp", "RxHttpPlugins")
        val converterName = ClassName("rxhttp.wrapper.callback", "IConverter")
        val cacheModeName = ClassName("rxhttp.wrapper.cache", "CacheMode")
        val cacheStrategyName = cacheModeName.peerClass("CacheStrategy")
        val t = TypeVariableName("T", ANY)
        val kClassName = ClassName("kotlin.reflect", "KClass").parameterizedBy(t)
        val javaTagType = ClassName("java.lang", "Class").parameterizedBy(WildcardTypeName.consumerOf(t))

        val wildcard = TypeVariableName("*")
        val listName = LIST.parameterizedBy("*")
        val mapName = MAP.parameterizedBy(STRING, wildcard)
        val mapStringName = MAP.parameterizedBy(STRING, STRING)

        val methodList = ArrayList<FunSpec>() //方法集合

        //添加构造方法
        val constructorFun = FunSpec.constructorBuilder()
            .addModifiers(KModifier.PROTECTED)
            .addParameter("param", typeVariableP)
            .build()

        val propertySpecs = mutableListOf<PropertySpec>()

        PropertySpec.builder("converter", converterName.copy(nullable = true), KModifier.PRIVATE)
            .mutable(true)
            .initializer("null")
            .build()
            .let { propertySpecs.add(it) }

        PropertySpec.builder("client", httpClient.copy(nullable = true), KModifier.PRIVATE)
            .mutable(true)
            .initializer("null")
            .build()
            .let { propertySpecs.add(it) }

        PropertySpec.builder("param", typeVariableP)
            .initializer("param")
            .build()
            .let { propertySpecs.add(it) }

        PropertySpec.builder("request", requestName.copy(true))
            .mutable(true)
            .initializer("null")
            .build()
            .let { propertySpecs.add(it) }

        val getUrlFun = FunSpec.getterBuilder()
            .addStatement("addDefaultDomainIfAbsent()")
            .addStatement("return param.url")
            .build()

        PropertySpec.builder("url", STRING)
            .getter(getUrlFun)
            .build()
            .let { propertySpecs.add(it) }

        val simpleUrlFun = FunSpec.getterBuilder()
            .addStatement("return param.simpleUrl")
            .build()

        PropertySpec.builder("simpleUrl", STRING)
            .getter(simpleUrlFun)
            .build()
            .let { propertySpecs.add(it) }

        val headersFun = FunSpec.getterBuilder()
            .addStatement("return param.headers")
            .build()

        PropertySpec.builder("headers", headerName)
            .getter(headersFun)
            .build()
            .let { propertySpecs.add(it) }

        val headersBuilderFun = FunSpec.getterBuilder()
            .addStatement("return param.headersBuilder")
            .build()

        PropertySpec.builder("headersBuilder", headerBuilderName)
            .getter(headersBuilderFun)
            .build()
            .let { propertySpecs.add(it) }

        val cacheStrategyFun = FunSpec.getterBuilder()
            .addStatement("return param.cacheStrategy")
            .build()

        PropertySpec.builder("cacheStrategy", cacheStrategyName)
            .getter(cacheStrategyFun)
            .build()
            .let { propertySpecs.add(it) }

        PropertySpec.builder("httpClient", httpClient)
            .getter(FunSpec.getterBuilder().addStatement("return client ?: %T.getHttpClient()", rxHttpPluginsName).build())
            .build()
            .let { propertySpecs.add(it) }

        for (timeout in listOf("connectTimeout", "readTimeout", "requestTimeout")) {
            FunSpec.builder(timeout)
                .addParameter(timeout, LONG)
                .addStatement("param.set%LMillis(%L)", timeout.replaceFirstChar { it.uppercase() }, timeout)
                .addStatement("return self()")
                .returns(typeVariableR)
                .build()
                .let { methodList.add(it) }
        }

        FunSpec.builder("writeTimeout")
            .addAnnotation(
                AnnotationSpec.builder(Deprecated::class)
                    .addMember("%S", "Configure independent write timeouts on the Ktor engine.")
                    .build()
            )
            .addParameter("writeTimeout", LONG)
            .addStatement("throw UnsupportedOperationException(%S)", "Configure the write timeout on the Ktor engine.")
            .returns(typeVariableR)
            .build()
            .let { methodList.add(it) }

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

        val codeBlock =
            """
                For example:

                ```
                RxHttp.get("/service/%L/...", 1)
                    .addQuery("size", 20)
                    ...
                ```
                 url = /service/1/...?size=20
            """.trimIndent()

        val companionBuilder = TypeSpec.companionObjectBuilder()

        methodMap.forEach { (key, value) ->
            val methodBuilder = FunSpec.builder(key).apply { if (!commonSources) jvmStatic() }
            if (key == "get") {
                methodBuilder.addKdoc(codeBlock, "%d")
            }
            methodBuilder
                .addParameter("url", STRING)
                .addParameter("formatArgs", ANY, true, KModifier.VARARG)
                .addStatement(
                    "return $value(%T.${key}(format(url, *formatArgs)))", paramClassName,
                )
                .returns(rxhttpKClass.peerClass(value))
                .build()
                .let { companionBuilder.addFunction(it) }
        }

        paramsVisitor?.apply {
            companionBuilder.addFunctions(getFunList(codeGenerator))
        }

        FunSpec.builder("format")
            .addKdoc("Returns a formatted string using the specified format string and arguments.")
            .addModifiers(KModifier.PRIVATE)
            .addParameter("url", STRING)
            .addParameter("formatArgs", ANY, true, KModifier.VARARG)
            .addStatement("return %M(url, *formatArgs)", MemberName("rxhttp.wrapper.utils", "formatUrl"))
            .returns(STRING)
            .build()
            .let { companionBuilder.addFunction(it) }

        FunSpec.builder("setUrl")
            .addParameter("url", STRING)
            .addStatement("param.setUrl(url)")
            .addStatement("return self()")
            .returns(typeVariableR)
            .build()
            .let { methodList.add(it) }

        FunSpec.builder("addPath")
            .addKdoc(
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
            .addParameter("name", STRING)
            .addParameter("value", ANY)
            .addStatement("param.addPath(name, value)")
            .addStatement("return self()")
            .returns(typeVariableR)
            .build()
            .let { methodList.add(it) }

        FunSpec.builder("addEncodedPath")
            .addParameter("name", STRING)
            .addParameter("value", ANY)
            .addStatement("param.addEncodedPath(name, value)")
            .addStatement("return self()")
            .returns(typeVariableR)
            .build()
            .let { methodList.add(it) }

        val isAddParam = ParameterSpec.builder("add", BOOLEAN)
            .defaultValue("true")
            .build()

        FunSpec.builder("setQuery")
            .apply { if (!commonSources) jvmOverloads() }
            .addParameter("key", STRING)
            .addParameter("value", ANY, true)
            .addParameter(isAddParam)
            .addStatement("if (add) param.setQuery(key, value)")
            .addStatement("return self()")
            .returns(typeVariableR)
            .build()
            .let { methodList.add(it) }

        FunSpec.builder("setEncodedQuery")
            .apply { if (!commonSources) jvmOverloads() }
            .addParameter("key", STRING)
            .addParameter("value", ANY, true)
            .addParameter(isAddParam)
            .addStatement("if (add) param.setEncodedQuery(key, value)")
            .addStatement("return self()")
            .returns(typeVariableR)
            .build()
            .let { methodList.add(it) }

        FunSpec.builder("removeAllQuery")
            .addParameter("key", STRING)
            .addStatement("param.removeAllQuery(key)")
            .addStatement("return self()")
            .returns(typeVariableR)
            .build()
            .let { methodList.add(it) }

        FunSpec.builder("addQuery")
            .addParameter("key", STRING)
            .addStatement("param.addQuery(key, null)")
            .addStatement("return self()")
            .returns(typeVariableR)
            .build()
            .let { methodList.add(it) }

        FunSpec.builder("addEncodedQuery")
            .addParameter("key", STRING)
            .addStatement("param.addEncodedQuery(key, null)")
            .addStatement("return self()")
            .returns(typeVariableR)
            .build()
            .let { methodList.add(it) }

        FunSpec.builder("addQuery")
            .apply { if (!commonSources) jvmOverloads() }
            .addParameter("key", STRING)
            .addParameter("value", ANY, true)
            .addParameter(isAddParam)
            .addStatement("if (add) param.addQuery(key, value)")
            .addStatement("return self()")
            .returns(typeVariableR)
            .build()
            .let { methodList.add(it) }

        FunSpec.builder("addEncodedQuery")
            .apply { if (!commonSources) jvmOverloads() }
            .addParameter("key", STRING)
            .addParameter("value", ANY, true)
            .addParameter(isAddParam)
            .addStatement("if (add) param.addEncodedQuery(key, value)")
            .addStatement("return self()")
            .returns(typeVariableR)
            .build()
            .let { methodList.add(it) }

        FunSpec.builder("addAllQuery")
            .addParameter("key", STRING)
            .addParameter("list", listName)
            .addStatement("param.addAllQuery(key, list)")
            .addStatement("return self()")
            .returns(typeVariableR)
            .build()
            .let { methodList.add(it) }

        FunSpec.builder("addAllEncodedQuery")
            .addParameter("key", STRING)
            .addParameter("list", listName)
            .addStatement("param.addAllEncodedQuery(key, list)")
            .addStatement("return self()")
            .returns(typeVariableR)
            .build()
            .let { methodList.add(it) }

        FunSpec.builder("addAllQuery")
            .addParameter("map", mapName)
            .addStatement("param.addAllQuery(map)")
            .addStatement("return self()")
            .returns(typeVariableR)
            .build()
            .let { methodList.add(it) }

        FunSpec.builder("addAllEncodedQuery")
            .addParameter("map", mapName)
            .addStatement("param.addAllEncodedQuery(map)")
            .addStatement("return self()")
            .returns(typeVariableR)
            .build()
            .let { methodList.add(it) }

        FunSpec.builder("addHeader")
            .apply { if (!commonSources) jvmOverloads() }
            .addParameter("line", STRING)
            .addParameter(isAddParam)
            .addStatement("if (add) param.addHeader(line)")
            .addStatement("return self()")
            .returns(typeVariableR)
            .build()
            .let { methodList.add(it) }

        FunSpec.builder("addNonAsciiHeader")
            .addKdoc("Add a header with the specified name and value. Does validation of header names, allowing non-ASCII values.")
            .addParameter("key", STRING)
            .addParameter("value", STRING)
            .addStatement("param.addNonAsciiHeader(key, value)")
            .addStatement("return self()")
            .returns(typeVariableR)
            .build()
            .let { methodList.add(it) }

        FunSpec.builder("setNonAsciiHeader")
            .addKdoc("Set a header with the specified name and value. Does validation of header names, allowing non-ASCII values.")
            .addParameter("key", STRING)
            .addParameter("value", STRING)
            .addStatement("param.setNonAsciiHeader(key, value)")
            .addStatement("return self()")
            .returns(typeVariableR)
            .build()
            .let { methodList.add(it) }

        FunSpec.builder("addHeader")
            .apply { if (!commonSources) jvmOverloads() }
            .addParameter("key", STRING)
            .addParameter("value", STRING)
            .addParameter(isAddParam)
            .addStatement("if (add) param.addHeader(key, value)")
            .addStatement("return self()")
            .returns(typeVariableR)
            .build()
            .let { methodList.add(it) }

        FunSpec.builder("addAllHeader")
            .addParameter("headers", mapStringName)
            .addStatement("param.addAllHeader(headers)")
            .addStatement("return self()")
            .returns(typeVariableR)
            .build()
            .let { methodList.add(it) }

        FunSpec.builder("addAllHeader")
            .addParameter("headers", headerName)
            .addStatement("param.addAllHeader(headers)")
            .addStatement("return self()")
            .returns(typeVariableR)
            .build()
            .let { methodList.add(it) }

        FunSpec.builder("setHeader")
            .addParameter("key", STRING)
            .addParameter("value", STRING)
            .addStatement("param.setHeader(key, value)")
            .addStatement("return self()")
            .returns(typeVariableR)
            .build()
            .let { methodList.add(it) }

        FunSpec.builder("setAllHeader")
            .addParameter("headers", mapStringName)
            .addStatement("param.setAllHeader(headers)")
            .addStatement("return self()")
            .returns(typeVariableR)
            .build()
            .let { methodList.add(it) }

        val endIndex = ParameterSpec.builder("endIndex", LONG)
            .defaultValue("-1L")
            .build()

        FunSpec.builder("setRangeHeader")
            .apply { if (!commonSources) jvmOverloads() }
            .addParameter("startIndex", LONG)
            .addParameter(endIndex)
            .addStatement("return setRangeHeader(startIndex, endIndex, false)")
            .returns(typeVariableR)
            .build()
            .let { methodList.add(it) }

        FunSpec.builder("setRangeHeader")
            .addParameter("startIndex", LONG)
            .addParameter("connectLastProgress", BOOLEAN)
            .addStatement("return setRangeHeader(startIndex, -1, connectLastProgress)")
            .returns(typeVariableR)
            .build()
            .let { methodList.add(it) }

        FunSpec.builder("setRangeHeader")
            .addKdoc(
                """
                设置断点下载开始/结束位置
                @param startIndex 断点下载开始位置
                @param endIndex 断点下载结束位置，默认为-1，即默认结束位置为文件末尾
                @param connectLastProgress 是否衔接上次的下载进度，该参数仅在带进度断点下载时生效
                """.trimIndent()
            )
            .addParameter("startIndex", LONG)
            .addParameter("endIndex", LONG)
            .addParameter("connectLastProgress", BOOLEAN)
            .addCode(
                """
                param.setRangeHeader(startIndex, endIndex, connectLastProgress)
                return self()
                """.trimIndent()
            )
            .returns(typeVariableR)
            .build()
            .let { methodList.add(it) }

        FunSpec.builder("removeAllHeader")
            .addParameter("key", STRING)
            .addStatement("param.removeAllHeader(key)")
            .addStatement("return self()")
            .returns(typeVariableR)
            .build()
            .let { methodList.add(it) }

        FunSpec.builder("setHeadersBuilder")
            .addParameter("builder", headerBuilderName)
            .addStatement("param.setHeadersBuilder(builder)")
            .addStatement("return self()")
            .returns(typeVariableR)
            .build()
            .let { methodList.add(it) }

        FunSpec.builder("setAssemblyEnabled")
            .addKdoc(
                """
                设置单个接口是否需要添加公共参数,
                即是否回调[RxHttpPlugins.setOnParamAssembly]方法设置的接口, 默认为true
                """.trimIndent()
            )
            .addParameter("enabled", BOOLEAN)
            .addStatement("param.setAssemblyEnabled(enabled)")
            .addStatement("return self()")
            .returns(typeVariableR)
            .build()
            .let { methodList.add(it) }

        FunSpec.builder("setDecoderEnabled")
            .addKdoc(
                """
                设置单个接口是否需要对Http返回的数据进行解码/解密,
                即是否回调[RxHttpPlugins.setResultDecoder]方法设置的接口, 默认为true
                """.trimIndent()
            )
            .addParameter("enabled", BOOLEAN)
            .addStatement("param.setDecoderEnabled(enabled)")
            .addStatement("return self()")
            .returns(typeVariableR)
            .build()
            .let { methodList.add(it) }

        FunSpec.builder("isAssemblyEnabled")
            .addStatement("return param.isAssemblyEnabled()")
            .returns(BOOLEAN)
            .build()
            .let { methodList.add(it) }

        FunSpec.builder("getHeader")
            .addParameter("key", STRING)
            .addStatement("return param.getHeader(key)")
            .returns(STRING.copy(nullable = true))
            .build()
            .let { methodList.add(it) }

        FunSpec.builder("tag")
            .addParameter("tag", ANY.copy(nullable = true))
            .addStatement("param.tag(tag)")
            .addStatement("return self()")
            .returns(typeVariableR)
            .build()
            .let { methodList.add(it) }

        FunSpec.builder("tag")
            .addModifiers(KModifier.OVERRIDE)
            .addTypeVariable(t)
            .addParameter("type", kClassName)
            .addParameter("tag", t.copy(nullable = true))
            .addStatement("param.tag(type, tag)")
            .addStatement("return self()")
            .returns(typeVariableR)
            .build()
            .let { methodList.add(it) }

        if (!commonSources) {
            FunSpec.builder("tag")
                .addTypeVariable(t)
                .addParameter("type", javaTagType)
                .addParameter("tag", t.copy(nullable = true))
                .addStatement("param.tag(type.kotlin, tag)")
                .addStatement("return self()")
                .returns(typeVariableR)
                .build()
                .let { methodList.add(it) }
        }

        FunSpec.builder("cacheControl")
            .addParameter("cacheControl", STRING)
            .addStatement("param.cacheControl(cacheControl)")
            .addStatement("return self()")
            .returns(typeVariableR)
            .build()
            .let { methodList.add(it) }

        FunSpec.builder("cacheControl")
            .addParameter("cacheControl", ClassName("io.ktor.http", "CacheControl"))
            .addStatement("param.cacheControl(cacheControl)")
            .addStatement("return self()")
            .returns(typeVariableR)
            .build()
            .let { methodList.add(it) }

        FunSpec.builder("setCacheKey")
            .addParameter("cacheKey", STRING)
            .addStatement("param.setCacheKey(cacheKey)")
            .addStatement("return self()")
            .returns(typeVariableR)
            .build()
            .let { methodList.add(it) }

        FunSpec.builder("setCacheValidTime")
            .addParameter("cacheValidTime", LONG)
            .addStatement("param.setCacheValidTime(cacheValidTime)")
            .addStatement("return self()")
            .returns(typeVariableR)
            .build()
            .let { methodList.add(it) }

        FunSpec.builder("setCacheMode")
            .addParameter("cacheMode", cacheModeName)
            .addStatement("param.setCacheMode(cacheMode)")
            .addStatement("return self()")
            .returns(typeVariableR)
            .build()
            .let { methodList.add(it) }

        FunSpec.builder("newCall")
            .addModifiers(KModifier.OVERRIDE)
            .addStatement("return %T.newCall(buildRequest(), httpClient)", rxHttpPluginsName)
            .returns(callName)
            .build()
            .let { methodList.add(it) }

        FunSpec.builder("buildRequest")
            .addCode(
                """
                request?.let { return it }
                doOnStart()
                return param.buildRequest().also { request = it }
                """.trimIndent()
            )
            .returns(requestName)
            .build()
            .let { methodList.add(it) }

        FunSpec.builder("doOnStart")
            .addModifiers(KModifier.PRIVATE)
            .addKdoc("请求开始前内部调用，用于添加默认域名等操作\n")
            .addStatement("converter?.let { param.setConverter(it) }")
            .addStatement("addDefaultDomainIfAbsent()")
            .build()
            .let { methodList.add(it) }

        converterVisitor?.apply {
            methodList.addAll(getFunList())
        }

        FunSpec.builder("setConverter")
            .addParameter("converter", converterName)
            .addCode(
                """
                this.converter = converter
                return self()
                """.trimIndent()
            )
            .returns(typeVariableR)
            .build()
            .let { methodList.add(it) }

        FunSpec.builder("setHttpClient")
            .addParameter("httpClient", httpClient)
            .addStatement("client = httpClient")
            .addStatement("return self()")
            .returns(typeVariableR)
            .build()
            .let { methodList.add(it) }

        ktorClientVisitor?.apply {
            methodList.addAll(getFunList())
        }

        defaultDomainVisitor?.apply {
            methodList.add(getFun())
        }

        domainVisitor?.apply {
            methodList.addAll(getFunList())
        }

        FunSpec.builder("setDomainIfAbsent")
            .addParameter("domain", STRING)
            .addCode(
                """
                val newUrl = addDomainIfAbsent(param.simpleUrl, domain)
                param.setUrl(newUrl)
                return self()
                """.trimIndent()
            )
            .returns(typeVariableR)
            .build()
            .let { methodList.add(it) }

        //对url添加域名方法
        FunSpec.builder("addDomainIfAbsent")
            .addModifiers(KModifier.PRIVATE)
            .addParameter("url", STRING)
            .addParameter("domain", STRING)
            .addCode(
                $$"""
                return 
                    if (url.startsWith("http")) {
                        url
                    } else if (url.startsWith("/")) {
                        val finalUrl = if (domain.endsWith("/")) url.substring(1) else url
                        "$domain$finalUrl"
                    } else if (domain.endsWith("/")) {
                        "$domain$url"
                    } else {
                        "$domain/$url"
                    }
                """.trimIndent()
            )
            .returns(STRING)
            .build()
            .let { methodList.add(it) }

        val suppressAnnotation = AnnotationSpec.builder(Suppress::class)
            .addMember("%S", "UNCHECKED_CAST")
            .build()

        FunSpec.builder("self")
            .addModifiers(KModifier.PRIVATE)
            .addAnnotation(suppressAnnotation)
            .addStatement("return this as R")
            .returns(typeVariableR)
            .build()
            .let { methodList.add(it) }

        val baseRxHttpName = rxhttpKClass.peerClass("BaseRxHttp")

        val rxHttpBuilder = TypeSpec.classBuilder(RxHttp)
            .primaryConstructor(constructorFun)
            .addType(companionBuilder.build())
            .addKdoc(
                """
                Github
                https://github.com/liujingxing/rxhttp
                https://github.com/liujingxing/rxhttp/wiki/FAQ
                https://github.com/liujingxing/rxhttp/wiki/更新日志
            """.trimIndent()
            )
            .addModifiers(KModifier.OPEN)
            .addTypeVariable(typeVariableP)
            .addTypeVariable(typeVariableR)
            .superclass(baseRxHttpName)
            .addProperties(propertySpecs)
            .addFunctions(methodList)
            .build()

        val kSFiles = mutableListOf<KSFile>()
        paramsVisitor?.originatingKSFiles?.let { kSFiles.addAll(it) }
        domainVisitor?.originatingKSFiles?.let { kSFiles.addAll(it) }
        converterVisitor?.originatingKSFiles?.let { kSFiles.addAll(it) }
        ktorClientVisitor?.originatingKSFiles?.let { kSFiles.addAll(it) }
        defaultDomainVisitor?.originatingKSFile?.let { kSFiles.add(it) }

        if (kSFiles.isEmpty()) {
            defaultKsFile?.let { kSFiles.add(it) }
        }
        FileSpec.builder(rxHttpPackage, RxHttp)
            .addType(rxHttpBuilder)
            .indent("    ")
            .build()
            .writeTo(codeGenerator, true, kSFiles)

        /*
        Aggregating vs Isolating
        使用原则:
        1、如果输出的文件与注解无关 或者 则使用Isolating隔离模式
        2、如果一个文件，有注解时需要输出，没有注解时，不输出，则使用Isolating隔离模式
        3、如果输出的文件与依赖于注解，有、无注解时，生成的内容不一样，则使用Aggregating聚合模式

        区别:
        1、Isolating隔离模式下，当一个源文件改动时，处理器只会处理这个文件
        2、Aggregating聚合模式下，任意一个源文件改动时，解析器不仅会处理这个文件，还会再次处理注解所在的源文件(如果没使用注解，则不会处理)
        3、不管是Aggregating还是Isolating，在输出文件时，都可以配置关联的源文件(originatingKSFiles)

        originatingKSFiles参数介绍：
        1、该参数仅在增量编译时起作用
        2、全量编译时，输出A、B、C三个文件，其中C配置了关联的源文件D，
        增量编译时，如果只输出了A、B两个文件，此时ksp会在备份文件中复制C文件到输出目录下(前提时源文件D没有更改)

        https://github.com/liujingxing/rxhttp/issues/489
        对于不使用任何注解的用户，RxHttp会在所有源文件中，取第一个作为Aggregating聚合模式的关联文件(originatingKSFiles)
         */
    }
}
