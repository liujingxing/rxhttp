package rxhttp.wrapper.param

import android.content.Context
import android.net.Uri
import rxhttp.wrapper.entity.UriRequestBody
import rxhttp.wrapper.utils.AndroidBodyUtil

import io.ktor.http.ContentType
import io.ktor.http.content.OutgoingContent
import kotlinx.io.bytestring.ByteString
import rxhttp.wrapper.param.BodyParam
import rxhttp.wrapper.entity.FileRequestBody
import rxhttp.wrapper.utils.BuildUtil
import java.io.File

/**
 * Github
 * https://github.com/liujingxing/rxhttp
 */
open class RxHttpBodyParam(param: BodyParam) : RxHttpAbstractBodyParam<BodyParam, RxHttpBodyParam>(param) {

    fun setBody(content: String, contentType: ContentType? = null): RxHttpBodyParam =
        setBody(BuildUtil.create(contentType, content))

    @JvmOverloads
    fun setBody(content: ByteString, contentType: ContentType? = null): RxHttpBodyParam =
        setBody(BuildUtil.create(contentType, content))

    @JvmOverloads
    fun setBody(
        content: ByteArray,
        contentType: ContentType? = null,
        offset: Int = 0,
        byteCount: Int = content.size - offset,
    ): RxHttpBodyParam = setBody(BuildUtil.create(contentType, content, offset, byteCount))


    @JvmOverloads
    fun setBody(
        file: File,
        contentType: ContentType? = BuildUtil.getMediaType(file.name),
    ): RxHttpBodyParam = setBody(FileRequestBody(file, 0, contentType))
    

    @JvmOverloads
    fun setBody(
        context: Context,
        uri: Uri,
        contentType: ContentType? = AndroidBodyUtil.getMediaTypeByUri(context, uri),
    ): RxHttpBodyParam = setBody(UriRequestBody(context, uri, 0, contentType))
    
    //Content-Type: application/json; charset=utf-8
    fun setBody(any: Any): RxHttpBodyParam = apply { param.setBody(any) }

    fun setBody(requestBody: OutgoingContent): RxHttpBodyParam = apply { param.setBody(requestBody) }
}
