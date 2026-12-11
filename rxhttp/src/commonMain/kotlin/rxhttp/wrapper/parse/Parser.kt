package rxhttp.wrapper.parse

import io.ktor.client.call.save
import io.ktor.client.statement.HttpResponse
import io.ktor.http.HttpStatusCode
import io.ktor.http.isSuccess
import rxhttp.wrapper.entity.OkResponse
import kotlin.reflect.KType

/** Reads the response within the request scope. */
fun interface Parser<T> {
    suspend fun onParse(response: HttpResponse): T
}

expect object SmartParser {
    fun <T> wrap(type: KType): Parser<T>
}

class OkResponseParser<T>(val parser: Parser<T>) : Parser<OkResponse<T?>> {
    override suspend fun onParse(response: HttpResponse): OkResponse<T?> {
        if (response.status.value == 204 || response.status.value == 205) return OkResponse.success(null, response)
        if (response.status == HttpStatusCode.NotModified) return OkResponse.error(response, ByteArray(0))
        val saved = response.call.save().response
        if (!saved.status.isSuccess()) return OkResponse.error(saved)
        return OkResponse.success(parser.onParse(saved), saved)
    }
}
