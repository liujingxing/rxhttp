package rxhttp.verification

import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import kotlinx.coroutines.flow.first
import rxhttp.toAwait
import rxhttp.toFlow
import rxhttp.verification.generated.RxHttp
import rxhttp.verification.generated.toAwaitText
import rxhttp.wrapper.annotation.DefaultDomain
import rxhttp.wrapper.entity.OkResponse
import rxhttp.wrapper.parse.Parser
import kotlin.reflect.KType
import kotlin.reflect.typeOf
import rxhttp.wrapper.annotation.Parser as ParserAnnotation

@DefaultDomain
const val BASE_URL = "https://rxhttp.test/"

suspend fun awaitItem(): String = RxHttp.get("items/%s", "tea")
    .addQuery("sort", "in stock")
    .toAwait<String>()
    .await()

suspend fun flowItem(): String = RxHttp.get("items/tea")
    .addQuery("sort", "in stock")
    .toFlow<String>()
    .first()

@ParserAnnotation(name = "Text")
class TextParser<T>(private val type: KType) : Parser<T> {
    @Suppress("UNCHECKED_CAST")
    override suspend fun onParse(response: HttpResponse): T {
        check(type == typeOf<String>())
        return response.bodyAsText() as T
    }
}

suspend fun awaitCustomItem(): OkResponse<String> = RxHttp.get("items/tea")
    .addQuery("sort", "in stock")
    .toAwaitText<OkResponse<String>>()
    .await()

fun buildItemRequest(): HttpRequestBuilder = RxHttp.get("items/tea")
    .addQuery("sort", "in stock")
    .buildRequest()
