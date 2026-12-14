package rxhttp.verification

import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.statement.HttpResponse
import kotlinx.io.bytestring.ByteString
import rxhttp.wrapper.annotation.DefaultDomain
import rxhttp.wrapper.annotation.Domain
import rxhttp.wrapper.param.RxHttp
import rxhttp.wrapper.parse.Parser
import rxhttp.wrapper.parse.SmartParser
import kotlin.reflect.KType
import kotlin.reflect.typeOf
import rxhttp.wrapper.annotation.Parser as ParserAnnotation

/**
 * - Author: liujingxing
 * - Date: 2026-12-11 18:04:21 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
object JvmRequests {
    @DefaultDomain
    const val BASE_URL = "https://rxhttp.test/"

    @Domain(name = "Mirror")
    const val MIRROR_URL = "https://mirror.rxhttp.test/"

    // 使用默认域名构建带查询参数和请求头的请求。
    fun buildDefaultRequest(): HttpRequestBuilder = RxHttp.get("items/%s", "tea")
        .addQuery("sort", "in stock")
        .addHeader("Accept", "application/json")
        .buildRequest()

    // 镜像域名只在请求尚无域名时生效。
    fun buildMirrorRequest(): HttpRequestBuilder =
        RxHttp.get("items/tea").setDomainToMirrorIfAbsent().buildRequest()

    // 验证生成的二进制重载可直接接收 ByteString。
    fun buildBinaryRequest(payload: ByteArray): HttpRequestBuilder =
        RxHttp.postBody("https://rxhttp.test/bytes").setBody(ByteString(payload)).buildRequest()
}

// JVM 生成代码应将嵌套的可空泛型完整传给解析器。
@ParserAnnotation(name = "Typed")
class TypedParser<T>(type: KType) : SmartParser<T>(type) {
    companion object {
        // 返回类型不匹配的同名方法不能抢占构造方法。
        inline fun <reified T> create(): KType = typeOf<T>()
    }
}

// 同时提供无业务参数的构造方法和工厂，以返回值区分生成代码使用的路径。
@ParserAnnotation(name = "Origin")
class OriginParser<T>(private val type: KType, private val origin: String) : Parser<String> {
    // 与工厂生成相同签名时应由工厂优先处理。
    constructor(type: KType) : this(type, "constructor")

    // 检查生成的入口是否保留嵌套可空泛型。
    override suspend fun onParse(response: HttpResponse): String {
        check(type == typeOf<List<Int?>>())
        return origin
    }

    companion object {
        // 无业务参数时标识工厂路径。
        inline fun <reified T> create(): OriginParser<T> = OriginParser(typeOf<T>(), "factory")
    }
}
