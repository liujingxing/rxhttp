package rxhttp.verification

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.test.runTest
import kotlinx.io.bytestring.ByteString
import rxhttp.RxHttpPlugins
import rxhttp.toAwait
import rxhttp.verification.generated.RxHttp
import rxhttp.wrapper.http.RxHttpCall
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals

class SharedRequestsTest {
    @Test
    fun usesGeneratedApiOnCurrentPlatform() = runTest {
        val client = HttpClient(MockEngine { request ->
            assertEquals("rxhttp.test", request.url.host)
            assertEquals("/items/tea", request.url.encodedPath)
            assertEquals("in stock", request.url.parameters["sort"])
            respond("tea")
        })
        try {
            RxHttpPlugins.init(client)
            val url = buildItemRequest().url.build()
            assertEquals("rxhttp.test", url.host)
            assertEquals("/items/tea", url.encodedPath)
            assertEquals("in stock", url.parameters["sort"])
            assertEquals("tea", awaitItem())
            assertEquals("tea", flowItem())
            val parsed = awaitCustomItem()
            val raw: HttpResponse = parsed.raw()
            assertEquals(HttpStatusCode.OK, raw.status)
            assertEquals("tea", parsed.body())
            val call: RxHttpCall = RxHttp.get("items/tea")
                .addQuery("sort", "in stock")
                .newCall()
            assertEquals("tea", call.useResponse { it.bodyAsText() })
        } finally {
            client.close()
        }
    }

    @Test
    fun sendsByteStringAsBinaryBody() = runTest {
        val payload = byteArrayOf(0, 1, -1)
        HttpClient(MockEngine { request ->
            assertEquals(ContentType.Application.OctetStream, request.body.contentType)
            assertContentEquals(payload, request.body.toByteArray())
            respond("received")
        }).use { client ->
            val result = RxHttp.postBody("https://rxhttp.test/bytes")
                .setHttpClient(client)
                .setBody(ByteString(payload), ContentType.Application.OctetStream)
                .toAwait<String>()
                .await()
            assertEquals("received", result)
        }
    }
}
