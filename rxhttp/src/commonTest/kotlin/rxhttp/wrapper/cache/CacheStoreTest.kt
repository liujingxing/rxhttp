package rxhttp.wrapper.cache

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.prepareRequest
import io.ktor.client.request.url
import io.ktor.client.statement.bodyAsChannel
import io.ktor.client.statement.bodyAsText
import io.ktor.utils.io.ByteChannel
import io.ktor.utils.io.readAvailable
import io.ktor.utils.io.writeFully
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlinx.io.files.SystemTemporaryDirectory
import rxhttp.wrapper.exception.CacheReadFailedException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

class CacheStoreTest {
    @Test
    fun cacheModesUseTheExpectedSourceAndRespectExpiry() = runTest {
        withStore { store, advance ->
            val requestUrl = "https://example.test/resources"
            val request = HttpRequestBuilder().apply { url(requestUrl) }
            var networkCount = 0
            var networkFails = false
            HttpClient(MockEngine {
                networkCount++
                if (networkFails) throw IOException("offline")
                respond("r$networkCount")
            }).use { client ->
                suspend fun execute(mode: CacheMode, validTime: Long = Long.MAX_VALUE): String =
                    store.execute(CacheStrategy(mode, validTime), requestUrl, request, client,
                        { consume -> client.prepareRequest(request).execute(consume) },
                        { it.bodyAsText() },
                    )

                assertEquals("r1", execute(CacheMode.ONLY_NETWORK))
                assertFailsWith<CacheReadFailedException> { execute(CacheMode.ONLY_CACHE) }
                assertEquals("r2", execute(CacheMode.READ_CACHE_FAILED_REQUEST_NETWORK))
                assertEquals("r2", execute(CacheMode.READ_CACHE_FAILED_REQUEST_NETWORK))
                assertEquals("r2", execute(CacheMode.ONLY_CACHE))
                assertEquals("r3", execute(CacheMode.NETWORK_SUCCESS_WRITE_CACHE))
                networkFails = true
                assertEquals("r3", execute(CacheMode.REQUEST_NETWORK_FAILED_READ_CACHE))
                advance(1000)
                assertFailsWith<CacheReadFailedException> { execute(CacheMode.ONLY_CACHE, validTime = 10) }
            }
        }
    }

    @Test
    fun anIncompleteNetworkBodyCannotReplaceTheCacheEntry() = runTest {
        withStore { store, _ ->
            val requestUrl = "https://example.test/resources"
            val request = HttpRequestBuilder().apply { url(requestUrl) }
            val strategy = CacheStrategy(CacheMode.NETWORK_SUCCESS_WRITE_CACHE)
            val original = "original"
            val unfinishedBody = ByteChannel(autoFlush = true)
            unfinishedBody.writeFully(byteArrayOf(42))
            var sendUnfinishedBody = false
            HttpClient(MockEngine {
                if (sendUnfinishedBody) respond(unfinishedBody) else respond(original)
            }).use { client ->
                store.execute(strategy, requestUrl, request, client, { consume ->
                    client.prepareRequest(request).execute(consume)
                }) { it.bodyAsText() }
                sendUnfinishedBody = true
                store.execute(strategy, requestUrl, request, client, { consume ->
                    client.prepareRequest(request).execute(consume)
                }) { response -> assertEquals(1, response.bodyAsChannel().readAvailable(ByteArray(1))) }
                val cached = store.execute(CacheStrategy(CacheMode.ONLY_CACHE), requestUrl, request, client, {
                    error("cache-only request reached network")
                }) { it.bodyAsText() }
                assertEquals(original, cached)
            }
        }
    }

    @OptIn(ExperimentalUuidApi::class)
    private suspend fun withStore(block: suspend (CacheStore, (Long) -> Unit) -> Unit) {
        val directory = Path(SystemTemporaryDirectory, "rxhttp-test-${Uuid.random()}")
        var now = 1_000L
        val store = CacheStore(directory.toString(), 128_000) { now }
        try {
            block(store) { now += it }
        } finally {
            store.removeAll()
            SystemFileSystem.delete(Path(directory, "rxhttp-v4"), mustExist = false)
            SystemFileSystem.delete(directory, mustExist = false)
        }
    }
}
