package rxhttp.verification

import io.ktor.client.call.replaceResponse
import io.ktor.client.plugins.api.createClientPlugin
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.statement.HttpReceivePipeline
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsBytes
import io.ktor.client.statement.bodyAsText
import io.ktor.client.statement.request
import io.ktor.http.ContentType
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.util.AttributeKey
import io.ktor.utils.io.ByteReadChannel
import kotlinx.coroutines.flow.first
import rxhttp.toAwait
import rxhttp.toFlow
import rxhttp.verification.generated.RxHttp
import rxhttp.verification.generated.toAwaitText
import rxhttp.wrapper.annotation.DefaultDomain
import rxhttp.wrapper.entity.RxHttpResponse
import rxhttp.wrapper.parse.Parser
import kotlin.reflect.KType
import kotlin.reflect.typeOf
import rxhttp.wrapper.annotation.Parser as ParserAnnotation

/**
 * - Author: liujingxing
 * - Date: 2026-12-11 18:04:21 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */

@DefaultDomain
const val BASE_URL = "https://rxhttp.test/"

// 通过生成的 Await 接口请求单个条目。
suspend fun awaitItem(): String = RxHttp.get("items/%s", "tea")
    .addQuery("sort", "in stock")
    .toAwait<String>()
    .await()

// 收集生成的 Flow 并提取条目。
suspend fun flowItem(): String = RxHttp.get("items/tea")
    .addQuery("sort", "in stock")
    .toFlow<String>()
    .first()

@ParserAnnotation(name = "Text")
class TextParser<T>(private val type: KType) : Parser<T> {
    // 消费响应并按目标类型返回解析结果。
    @Suppress("UNCHECKED_CAST")
    override suspend fun onParse(response: HttpResponse): T {
        check(type == typeOf<String>())
        return response.bodyAsText() as T
    }
}

// 验证自定义解析器可与响应包装组合。
suspend fun awaitCustomItem(): RxHttpResponse<String?> = RxHttp.get("items/tea")
    .addQuery("sort", "in stock")
    .toAwaitText<String>()
    .toAwaitRxHttpResponse()
    .await()

// 构造消费项目的示例请求供检查。
fun buildItemRequest(): HttpRequestBuilder = RxHttp.get("items/tea")
    .addQuery("sort", "in stock")
    .buildRequest()

val Decrypt = AttributeKey<Boolean>("ExampleDecrypt")

// 仅示范约定返回小段密文的接口，实际解密由业务方提供。
fun responseDecryption(decrypt: (ByteArray) -> ByteArray) = createClientPlugin("ResponseDecryption") {
    client.receivePipeline.intercept(HttpReceivePipeline.After) {
        val response = subject
        // 只处理明确启用的成功响应，不拦截下载和普通请求。
        if (response.request.attributes.getOrNull(Decrypt) != true ||
            response.status != HttpStatusCode.OK || response.headers["X-Encrypted"] != "true"
        ) return@intercept
        val bytes = decrypt(response.bodyAsBytes())
        // 新正文是 UTF-8 JSON，不能继续使用密文的类型和长度。
        val headers = Headers.build {
            appendAll(response.headers)
            remove("X-Encrypted")
            remove(HttpHeaders.ContentEncoding)
            set(HttpHeaders.ContentLength, bytes.size.toString())
            set(HttpHeaders.ContentType, ContentType.Application.Json.toString())
        }
        proceedWith(response.call.replaceResponse(headers) { ByteReadChannel(bytes) }.response)
    }
}
