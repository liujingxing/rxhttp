package com.rxhttp.compiler.ksp

import com.google.devtools.ksp.processing.CodeGenerator
import com.google.devtools.ksp.processing.Dependencies
import com.google.devtools.ksp.symbol.KSFile
import com.rxhttp.compiler.rxHttpPackage
import com.rxhttp.compiler.commonSources


/**
 * User: ljx
 * Date: 2020/3/31
 * Time: 23:36
 */
class KClassHelper(
    private val isAndroidPlatform: Boolean
) {

    private fun isAndroid(s: String) = if (isAndroidPlatform) s else ""
    private fun isJvm(s: String) = if (!commonSources) s else ""
    private val jsonPackage get() = if (commonSources) "kotlinx.serialization.json" else "com.google.gson"
    private val jvmOverloads get() = isJvm("@JvmOverloads")

    fun generatorStaticClass(codeGenerator: CodeGenerator) {
        generatorRxHttpAbstractBodyParam(codeGenerator)
        generatorRxHttpBodyParam(codeGenerator)
        generatorRxHttpFormParam(codeGenerator)
        generatorRxHttpNoBodyParam(codeGenerator)
        generatorRxHttpJsonParam(codeGenerator)
        generatorRxHttpJsonArrayParam(codeGenerator)
    }

    private fun generatorRxHttpAbstractBodyParam(codeGenerator: CodeGenerator) {
        generatorClass(
            codeGenerator, "RxHttpAbstractBodyParam", """
                package $rxHttpPackage
                
                import rxhttp.wrapper.BodyParamFactory
                import rxhttp.wrapper.param.AbstractBodyParam

                /**
                 * Github
                 * https://github.com/liujingxing/rxhttp
                 * https://github.com/liujingxing/rxhttp/wiki/FAQ
                 * https://github.com/liujingxing/rxhttp/wiki/更新日志
                 */
                open class RxHttpAbstractBodyParam<P : AbstractBodyParam<P>, R : RxHttpAbstractBodyParam<P, R>> 
                protected constructor(
                    param: P
                ) : RxHttp<P, R>(param), BodyParamFactory {

                }
            """.trimIndent()
        )
    }

    private fun generatorRxHttpNoBodyParam(codeGenerator: CodeGenerator) {
        generatorClass(
            codeGenerator, "RxHttpNoBodyParam", """
            package $rxHttpPackage

            import rxhttp.wrapper.param.NoBodyParam

            /**
             * Github
             * https://github.com/liujingxing/rxhttp
             * https://github.com/liujingxing/rxhttp/wiki/FAQ
             * https://github.com/liujingxing/rxhttp/wiki/更新日志
             */
            open class RxHttpNoBodyParam(param: NoBodyParam) : RxHttp<NoBodyParam, RxHttpNoBodyParam>(param) {
            
                ${jvmOverloads}
                fun add(key: String, value: Any?, add: Boolean = true): RxHttpNoBodyParam = apply {
                    if (add) addQuery(key, value)
                }
            
                fun addAll(map: Map<String, *>): RxHttpNoBodyParam = addAllQuery(map)
            
                fun addEncoded(key: String, value: Any?): RxHttpNoBodyParam = addEncodedQuery(key, value)
            
                fun addAllEncoded(map: Map<String, *>): RxHttpNoBodyParam = addAllEncodedQuery(map)
            }

        """.trimIndent()
        )
    }


    private fun generatorRxHttpBodyParam(codeGenerator: CodeGenerator) {
        generatorClass(
            codeGenerator, "RxHttpBodyParam", """
            package $rxHttpPackage
            ${isAndroid("""
            import android.content.Context
            import android.net.Uri
            import rxhttp.wrapper.entity.UriRequestBody
            import rxhttp.wrapper.utils.AndroidBodyUtil
            """)}
            import io.ktor.http.ContentType
            import io.ktor.http.content.OutgoingContent
            import kotlinx.io.bytestring.ByteString
            import rxhttp.wrapper.param.BodyParam
            ${isJvm("import rxhttp.wrapper.entity.FileRequestBody")}
            import rxhttp.wrapper.utils.BuildUtil
            ${isJvm("import java.io.File")}

            /**
             * Github
             * https://github.com/liujingxing/rxhttp
             */
            open class RxHttpBodyParam(param: BodyParam) : RxHttpAbstractBodyParam<BodyParam, RxHttpBodyParam>(param) {

                fun setBody(content: String, contentType: ContentType? = null): RxHttpBodyParam =
                    setBody(BuildUtil.create(contentType, content))

                ${jvmOverloads}
                fun setBody(content: ByteString, contentType: ContentType? = null): RxHttpBodyParam =
                    setBody(BuildUtil.create(contentType, content))

                ${jvmOverloads}
                fun setBody(
                    content: ByteArray,
                    contentType: ContentType? = null,
                    offset: Int = 0,
                    byteCount: Int = content.size - offset,
                ): RxHttpBodyParam = setBody(BuildUtil.create(contentType, content, offset, byteCount))

                ${isJvm("""
                @JvmOverloads
                fun setBody(
                    file: File,
                    contentType: ContentType? = BuildUtil.getMediaType(file.name),
                ): RxHttpBodyParam = setBody(FileRequestBody(file, 0, contentType))
                """)}
                ${isAndroid("""
                ${jvmOverloads}
                fun setBody(
                    context: Context,
                    uri: Uri,
                    contentType: ContentType? = AndroidBodyUtil.getMediaTypeByUri(context, uri),
                ): RxHttpBodyParam = setBody(UriRequestBody(context, uri, 0, contentType))
                """)}
                //Content-Type: application/json; charset=utf-8
                fun setBody(any: Any): RxHttpBodyParam = apply { param.setBody(any) }

                fun setBody(requestBody: OutgoingContent): RxHttpBodyParam = apply { param.setBody(requestBody) }
            }

        """.trimIndent()
        )
    }

    private fun generatorRxHttpFormParam(codeGenerator: CodeGenerator) {
        generatorClass(
            codeGenerator, "RxHttpFormParam", """
            package $rxHttpPackage

            ${isAndroid("import android.content.Context")}
            ${isAndroid("import android.net.Uri")}
            ${isAndroid("import rxhttp.wrapper.entity.UriRequestBody")}
            ${isAndroid("import rxhttp.wrapper.utils.AndroidBodyUtil")}
            import io.ktor.http.Headers
            import io.ktor.http.ContentType
            import io.ktor.http.content.PartData
            import io.ktor.http.content.OutgoingContent
            ${isJvm("import rxhttp.wrapper.entity.FileRequestBody")}
            ${isJvm("import rxhttp.wrapper.entity.UpFile")}
            import rxhttp.wrapper.param.FormParam
            import rxhttp.wrapper.utils.BuildUtil
            ${isAndroid("import rxhttp.wrapper.utils.displayName")}
            ${isJvm("import java.io.File")}


            /**
             * Github
             * https://github.com/liujingxing/rxhttp
             * https://github.com/liujingxing/rxhttp/wiki/FAQ
             * https://github.com/liujingxing/rxhttp/wiki/更新日志
             */
            open class RxHttpFormParam(param: FormParam) : RxHttpAbstractBodyParam<FormParam, RxHttpFormParam>(param) {
                
                ${jvmOverloads}
                fun add(key: String, value: Any?, add: Boolean = true): RxHttpFormParam = apply {
                    if (add) param.add(key, value)
                }    

                fun addAll(map: Map<String, *>): RxHttpFormParam = apply { param.addAll(map) }

                fun addEncoded(key: String, value: Any?): RxHttpFormParam = apply { param.addEncoded(key, value) }

                fun addAllEncoded(map: Map<String, *>): RxHttpFormParam = apply { param.addAllEncoded(map) }

                fun removeAllBody(): RxHttpFormParam = apply { param.removeAllBody() }

                fun removeAllBody(key: String): RxHttpFormParam = apply { param.removeAllBody(key) }

                fun set(key: String, value: Any?): RxHttpFormParam = apply { param.set(key, value) }

                fun setEncoded(key: String, value: Any?): RxHttpFormParam = apply { param.setEncoded(key, value) }

                fun addFile(key: String, filePath: String?): RxHttpFormParam = apply {
                    if (filePath != null) {
                        val filename = filePath.substringAfterLast('/').substringAfterLast('\\')
                        addFormDataPart(key, filename, BuildUtil.fileBody(filePath, BuildUtil.getMediaType(filename)))
                    }
                }

                ${isJvm("""
                ${jvmOverloads}
                fun addFile(key: String, file: File?, filename: String? = file?.name): RxHttpFormParam =
                    if (file == null) this else addFile(UpFile(key, file, filename))

                fun addFiles(fileList: List<UpFile>): RxHttpFormParam = apply { fileList.forEach { addFile(it) } }

                fun <T> addFiles(fileMap: Map<String, T>): RxHttpFormParam = apply {
                    fileMap.forEach { (key, value) -> addFile(key, value) }
                }

                fun <T> addFiles(key: String, files: List<T>): RxHttpFormParam = apply {
                    files.forEach { addFile(key, it) }
                }

                private fun addFile(key: String, file: Any?) {
                    if (file is File) {
                        addFile(key, file)
                    } else if (file is String) {
                        addFile(key, file)
                    } else if (file != null) {
                        throw IllegalArgumentException("Incoming data type exception, it must be String or File")
                    }
                }

                fun addFile(upFile: UpFile): RxHttpFormParam = apply {
                    val requestBody = FileRequestBody(upFile.file, upFile.skipSize, BuildUtil.getMediaType(upFile.filename))
                    addFormDataPart(upFile.key, upFile.filename, requestBody)
                }
                """)}

                ${jvmOverloads}
                fun addPart(
                    content: ByteArray,
                    contentType: ContentType? = null,
                    offset: Int = 0,
                    byteCount: Int = content.size - offset
                ): RxHttpFormParam = addPart(BuildUtil.create(contentType, content, offset, byteCount))
                ${isAndroid("""
                ${jvmOverloads}
                fun addPart(
                    context: Context,
                    uri: Uri,
                    contentType: ContentType? = AndroidBodyUtil.getMediaTypeByUri(context, uri)
                ): RxHttpFormParam = addPart(UriRequestBody(context, uri, 0, contentType))

                ${jvmOverloads}
                fun addPart(
                    context: Context,
                    key: String,
                    uri: Uri,
                    contentType: ContentType? = AndroidBodyUtil.getMediaTypeByUri(context, uri)
                ): RxHttpFormParam = addPart(context, key, uri.displayName(context), uri, contentType)

                ${jvmOverloads}
                fun addPart(
                    context: Context,
                    key: String,
                    filename: String?,
                    uri: Uri,
                    contentType: ContentType? = AndroidBodyUtil.getMediaTypeByUri(context, uri)
                ): RxHttpFormParam = addFormDataPart(key, filename, UriRequestBody(context, uri, 0, contentType))

                fun addParts(context: Context, uriMap: Map<String, Uri>): RxHttpFormParam = apply {
                    uriMap.forEach { (key, value) -> addPart(context, key, value) }
                }

                fun addParts(context: Context, uris: List<Uri>): RxHttpFormParam = apply {
                    uris.forEach { addPart(context, it) }
                }

                fun addParts(context: Context, uris: List<Uri>, contentType: ContentType?): RxHttpFormParam = apply {
                    uris.forEach { addPart(context, it, contentType) }
                }

                fun addParts(context: Context, key: String, uris: List<Uri>): RxHttpFormParam = apply {
                    uris.forEach { addPart(context, key, it) }
                }

                fun addParts(context: Context, key: String, uris: List<Uri>, contentType: ContentType?): RxHttpFormParam = apply {
                    uris.forEach { addPart(context, key, it, contentType) }
                }
                """)}
                fun addPart(requestBody: OutgoingContent): RxHttpFormParam = addPart(BuildUtil.part(requestBody))

                fun addPart(headers: Headers?, requestBody: OutgoingContent): RxHttpFormParam =
                    addPart(BuildUtil.part(headers, requestBody))

                fun addFormDataPart(
                    key: String,
                    fileName: String?,
                    requestBody: OutgoingContent
                ): RxHttpFormParam = addPart(BuildUtil.part(key, fileName, requestBody))

                fun addPart(key: String, requestBody: OutgoingContent): RxHttpFormParam = addFormDataPart(key, null, requestBody)
                
                fun addParts(partMap: Map<String, OutgoingContent>): RxHttpFormParam = apply {
                    partMap.forEach { (key, value) -> addPart(key, value) } 
                }

                fun addPart(part: PartData): RxHttpFormParam = apply { param.addPart(part) }
                
                fun addParts(parts: List<PartData>): RxHttpFormParam = apply { parts.forEach { addPart(it) } }

                //Set content-type to multipart/form-data
                fun setMultiForm(): RxHttpFormParam = setMultiType(ContentType("multipart", "form-data"))

                //Set content-type to multipart/mixed
                fun setMultiMixed(): RxHttpFormParam = setMultiType(ContentType("multipart", "mixed"))

                //Set content-type to multipart/alternative
                fun setMultiAlternative(): RxHttpFormParam = setMultiType(ContentType("multipart", "alternative"))

                //Set content-type to multipart/digest
                fun setMultiDigest(): RxHttpFormParam = setMultiType(ContentType("multipart", "digest"))

                //Set content-type to multipart/parallel
                fun setMultiParallel(): RxHttpFormParam = setMultiType(ContentType("multipart", "parallel"))

                //Set the MIME type
                fun setMultiType(multiType: ContentType?): RxHttpFormParam = apply { param.setMultiType(multiType) }
            }

        """.trimIndent()
        )
    }

    private fun generatorRxHttpJsonParam(codeGenerator: CodeGenerator) {
        generatorClass(
            codeGenerator, "RxHttpJsonParam", """
            package $rxHttpPackage

            import $jsonPackage.JsonObject
            
            import rxhttp.wrapper.param.JsonParam
            /**
             * Github
             * https://github.com/liujingxing/rxhttp
             * https://github.com/liujingxing/rxhttp/wiki/FAQ
             * https://github.com/liujingxing/rxhttp/wiki/更新日志
             */
            open class RxHttpJsonParam(param: JsonParam) : RxHttpAbstractBodyParam<JsonParam, RxHttpJsonParam>(param) {
            
                ${jvmOverloads}
                fun add(key: String, value: Any?, add: Boolean = true): RxHttpJsonParam = apply {
                    if (add) param.add(key, value)
                }
            
                fun addAll(map: Map<String, *>): RxHttpJsonParam = apply { param.addAll(map) }
            
                /**
                 * 将Json对象里面的key-value逐一取出，添加到另一个Json对象中，
                 * 输入非Json对象将抛出[IllegalStateException]异常
                 */
                fun addAll(jsonObject: String): RxHttpJsonParam = apply { param.addAll(jsonObject.toString()) }
            
                /**
                 * 将Json对象里面的key-value逐一取出，添加到另一个Json对象中
                 */
                fun addAll(jsonObject: JsonObject): RxHttpJsonParam = apply { param.addAll(jsonObject.toString()) }
            
                /**
                 * 添加一个JsonElement对象(Json对象、json数组等)
                 */
                fun addJsonElement(key: String, jsonElement: String): RxHttpJsonParam = apply {
                    param.addJsonElement(key, jsonElement)
                }
            }

        """.trimIndent()
        )
    }

    private fun generatorRxHttpJsonArrayParam(codeGenerator: CodeGenerator) {
        generatorClass(
            codeGenerator, "RxHttpJsonArrayParam", """
            package $rxHttpPackage

            import $jsonPackage.JsonArray
            import $jsonPackage.JsonObject
            
            import rxhttp.wrapper.param.JsonArrayParam

            /**
             * Github
             * https://github.com/liujingxing/rxhttp
             * https://github.com/liujingxing/rxhttp/wiki/FAQ
             * https://github.com/liujingxing/rxhttp/wiki/更新日志
             */
            open class RxHttpJsonArrayParam(param: JsonArrayParam) : RxHttpAbstractBodyParam<JsonArrayParam, RxHttpJsonArrayParam>(param) {
            
                ${jvmOverloads}
                fun add(key: String, value: Any?, add: Boolean = true): RxHttpJsonArrayParam = apply {
                    if (add) param.add(key, value)
                }
            
                fun addAll(map: Map<String, *>): RxHttpJsonArrayParam = apply { param.addAll(map) }
            
                fun add(any: Any): RxHttpJsonArrayParam = apply { param.add(any) }
            
                fun addAll(list: List<*>): RxHttpJsonArrayParam = apply {  param.addAll(list) }
            
                /**
                 * 添加多个对象，将字符串转JsonElement对象,并根据不同类型,执行不同操作,可输入任意非空字符串
                 */
                fun addAll(jsonElement: String): RxHttpJsonArrayParam = apply { param.addAll(jsonElement) }
            
                fun addAll(jsonArray: JsonArray): RxHttpJsonArrayParam = apply { param.addAll(jsonArray.toString()) }
            
                /**
                 * 将Json对象里面的key-value逐一取出，添加到Json数组中，成为单独的对象
                 */
                fun addAll(jsonObject: JsonObject): RxHttpJsonArrayParam = apply { param.addAll(jsonObject.toString()) }
            
                fun addJsonElement(jsonElement: String): RxHttpJsonArrayParam = apply { param.addJsonElement(jsonElement) }
            
                /**
                 * 添加一个JsonElement对象(Json对象、json数组等)
                 */
                fun addJsonElement(key: String, jsonElement: String): RxHttpJsonArrayParam = apply {
                    param.addJsonElement(key, jsonElement)
                }
            }

        """.trimIndent()
        )
    }

    private fun generatorClass(codeGenerator: CodeGenerator, className: String, content: String) {
        codeGenerator.createNewFile(
            Dependencies(false, *emptyList<KSFile>().toTypedArray()),
            rxHttpPackage,
            className,
        ).use {
            it.write(content.toByteArray())
        }
    }
}
