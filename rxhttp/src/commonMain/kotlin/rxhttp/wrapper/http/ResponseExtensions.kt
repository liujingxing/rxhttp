package rxhttp.wrapper.http

import io.ktor.client.HttpClient
import io.ktor.client.call.HttpClientCall
import io.ktor.client.call.replaceResponse
import io.ktor.client.call.save
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.HttpResponseData
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.client.utils.EmptyContent
import io.ktor.http.Headers
import io.ktor.http.HttpProtocolVersion
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.OutgoingContent
import io.ktor.http.isSuccess
import io.ktor.util.date.GMTDate
import io.ktor.utils.io.ByteReadChannel
import io.ktor.utils.io.InternalAPI
import kotlinx.coroutines.currentCoroutineContext
import rxhttp.wrapper.exception.HttpStatusCodeException

@OptIn(InternalAPI::class)
internal val HttpResponse.rawBodyChannel: ByteReadChannel
    get() = rawContent

internal fun HttpResponse.withContent(content: ByteReadChannel): HttpResponse =
    call.replaceResponse { content }.response

@OptIn(InternalAPI::class)
internal suspend fun cacheResponse(
    client: HttpClient,
    request: HttpRequestBuilder,
    status: HttpStatusCode,
    headers: Headers,
    content: ByteReadChannel,
): HttpResponse {
    val builder = HttpRequestBuilder().takeFrom(request)
    if (builder.body !is OutgoingContent) builder.setBody(EmptyContent)
    return HttpClientCall(
        client,
        builder.build(),
        HttpResponseData(status, GMTDate(), headers, HttpProtocolVersion.HTTP_1_1, content, currentCoroutineContext()),
    ).response
}

internal suspend fun HttpResponse.requireSuccessful() {
    if (!status.isSuccess()) {
        if (status == HttpStatusCode.NotModified) throw HttpStatusCodeException(this, "")
        val saved = call.save().response
        throw HttpStatusCodeException(saved, saved.bodyAsText())
    }
}

internal expect fun decodeText(bytes: ByteArray, charset: String?): String
