package rxhttp.wrapper.cache

import io.ktor.client.HttpClient
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.request
import io.ktor.http.Headers
import io.ktor.http.HeadersBuilder
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentLength
import io.ktor.util.date.getTimeMillis
import io.ktor.util.sha1
import io.ktor.utils.io.ByteReadChannel
import io.ktor.utils.io.InternalAPI
import io.ktor.utils.io.readAvailable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.io.Buffer
import kotlinx.io.IOException
import kotlinx.io.Sink
import kotlinx.io.Source
import kotlinx.io.buffered
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlinx.io.readString
import rxhttp.wrapper.exception.CacheReadFailedException
import rxhttp.wrapper.http.cacheResponse
import rxhttp.wrapper.http.rawBodyChannel
import rxhttp.wrapper.http.withContent
import kotlin.concurrent.Volatile
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

class CacheStore internal constructor(
    directory: String,
    private val maxSize: Long,
    private val clock: () -> Long = ::getTimeMillis,
) {
    private val directory = Path(directory, "rxhttp-v4")
    private val mutex = Mutex()
    private val accessTimes = mutableMapOf<Path, Long>()
    private var generation = 0L

    init {
        require(maxSize > 0) { "maxSize > 0 required but it was $maxSize" }
    }

    suspend fun size(): Long = withContext(Dispatchers.IO) {
        mutex.withLock { entries().sumOf { it.second } }
    }

    suspend fun remove(key: String) = withContext(Dispatchers.IO) {
        mutex.withLock {
            generation++
            val entry = pathFor(key)
            SystemFileSystem.delete(entry, mustExist = false)
            accessTimes.remove(entry)
            Unit
        }
    }

    suspend fun removeAll() = withContext(Dispatchers.IO) {
        mutex.withLock {
            generation++
            for ((path, _) in entries()) SystemFileSystem.delete(path, mustExist = false)
            accessTimes.clear()
        }
    }

    internal suspend fun <T> execute(
        strategy: CacheStrategy,
        key: String,
        request: HttpRequestBuilder,
        client: HttpClient,
        network: suspend (suspend (HttpResponse) -> T) -> T,
        consume: suspend (HttpResponse) -> T,
    ): T {
        val mode = strategy.cacheMode
        if (mode == CacheMode.ONLY_NETWORK) return network(consume)
        val path = pathFor(key)
        suspend fun cached(): CachedResponse? = read(path, strategy.cacheValidTime)
        if (mode == CacheMode.ONLY_CACHE || mode == CacheMode.READ_CACHE_FAILED_REQUEST_NETWORK) {
            cached()?.let { return it.consume(client, request, consume) }
            if (mode == CacheMode.ONLY_CACHE) throw CacheReadFailedException("Cache read failed")
        }
        var receivedResponse = false
        return try {
            network { response ->
                receivedResponse = true
                if (request.headers[HttpHeaders.Range] != null ||
                    response.status != HttpStatusCode.PartialContent
                ) {
                    write(path, response, consume)
                } else {
                    consume(response)
                }
            }
        } catch (failure: IOException) {
            currentCoroutineContext().ensureActive()
            if (!receivedResponse && mode == CacheMode.REQUEST_NETWORK_FAILED_READ_CACHE) {
                cached()?.let { return it.consume(client, request, consume) }
            }
            throw failure
        }
    }

    private suspend fun read(path: Path, maxAgeMillis: Long): CachedResponse? =
        withContext(NonCancellable + Dispatchers.IO) {
            mutex.withLock {
                val source = ignoreCacheFailure { SystemFileSystem.source(path).buffered() }
                    ?: return@withLock null
                val cached = ignoreCacheFailure {
                    val receivedAt = source.readLong()
                    if (maxAgeMillis != Long.MAX_VALUE && clock() - receivedAt > maxAgeMillis) {
                        return@ignoreCacheFailure null
                    }
                    val status = source.readInt()
                    val statusText = source.readField()
                    val headerCount = source.readInt()
                    require(headerCount in 0..4096)
                    val headers = HeadersBuilder().apply {
                        repeat(headerCount) { append(source.readField(), source.readField()) }
                    }.build()
                    CachedResponse(HttpStatusCode(status, statusText), headers, CachedChannel(source))
                }
                if (cached == null) ignoreCacheFailure { source.close() }
                else accessTimes[path] = clock()
                cached
            }
        }

    @OptIn(ExperimentalUuidApi::class)
    private suspend fun <T> write(
        path: Path,
        response: HttpResponse,
        consume: suspend (HttpResponse) -> T,
    ): T {
        val temporary = Path(directory, "${Uuid.random()}.tmp")
        val startGeneration = mutex.withLock { generation }
        val sink = withContext(NonCancellable + Dispatchers.IO) {
            ignoreCacheFailure {
                SystemFileSystem.createDirectories(directory)
                val output = SystemFileSystem.sink(temporary).buffered()
                try {
                    output.writeLong(clock())
                    output.writeInt(response.status.value)
                    output.writeField(response.status.description)
                    val entries = response.headers.entries()
                    output.writeInt(entries.sumOf { it.value.size })
                    entries.forEach { (name, values) ->
                        values.forEach { value ->
                            output.writeField(name)
                            output.writeField(value)
                        }
                    }
                    output
                } catch (failure: Throwable) {
                    ignoreCacheFailure { output.close() }
                    ignoreCacheFailure { SystemFileSystem.delete(temporary, mustExist = false) }
                    throw failure
                }
            }
        } ?: return consume(response)
        val expectedLength = response.contentLength()?.takeIf {
            it >= 0 && response.request.method != HttpMethod.Head &&
                response.status.value !in setOf(204, 205, 304) &&
                response.headers[HttpHeaders.ContentEncoding] == null
        }
        val channel = CachingChannel(response.rawBodyChannel, sink, maxSize, expectedLength)
        try {
            currentCoroutineContext().ensureActive()
            return consume(response.withContent(channel)).also {
                if (channel.finish()) {
                    withContext(Dispatchers.IO) {
                        mutex.withLock {
                            ignoreCacheFailure {
                                sink.close()
                                if (startGeneration == generation &&
                                    SystemFileSystem.metadataOrNull(temporary)?.size?.let { it <= maxSize } == true
                                ) {
                                    SystemFileSystem.atomicMove(temporary, path)
                                    accessTimes[path] = clock()
                                    trim()
                                }
                            }
                        }
                    }
                }
            }
        } finally {
            withContext(NonCancellable + Dispatchers.IO) {
                channel.finish()
                ignoreCacheFailure { sink.close() }
                ignoreCacheFailure { SystemFileSystem.delete(temporary, mustExist = false) }
            }
        }
    }

    private fun entries(): List<Pair<Path, Long>> {
        if (!SystemFileSystem.exists(directory)) return emptyList()
        return SystemFileSystem.list(directory).mapNotNull { path ->
            if (!path.name.endsWith(".entry")) return@mapNotNull null
            SystemFileSystem.metadataOrNull(path)?.takeIf { it.isRegularFile }?.let { path to it.size }
        }
    }

    private fun trim() {
        val entries = entries()
        var size = entries.sumOf { it.second }
        if (size <= maxSize) return
        val byAge = entries.sortedBy { (path, _) ->
            accessTimes[path] ?: ignoreCacheFailure {
                SystemFileSystem.source(path).buffered().use { it.readLong() }
            } ?: Long.MIN_VALUE
        }
        for ((path, bytes) in byAge) {
            SystemFileSystem.delete(path, mustExist = false)
            accessTimes.remove(path)
            size -= bytes
            if (size <= maxSize) break
        }
    }

    private fun pathFor(key: String): Path =
        Path(directory, "${sha1(key.encodeToByteArray()).toHexString()}.entry")
}

private class CachedResponse(
    private val status: HttpStatusCode,
    private val headers: Headers,
    private val stream: CachedChannel,
) {
    suspend fun <T> consume(
        client: HttpClient,
        request: HttpRequestBuilder,
        block: suspend (HttpResponse) -> T,
    ): T {
        try {
            currentCoroutineContext().ensureActive()
            return block(cacheResponse(client, request, status, headers, stream))
        } finally {
            withContext(NonCancellable + Dispatchers.IO) { stream.cancel(null) }
        }
    }
}

@OptIn(InternalAPI::class)
private class CachedChannel(private val source: Source) : ByteReadChannel {
    override val readBuffer = Buffer()
    private var endOfFile = false
    override var closedCause: Throwable? = null
        private set
    override val isClosedForRead: Boolean
        get() = endOfFile && readBuffer.exhausted()

    override suspend fun awaitContent(min: Int): Boolean = withContext(Dispatchers.IO) {
        closedCause?.let { throw it }
        while (!endOfFile && readBuffer.size < min) {
            endOfFile = source.readAtMostTo(readBuffer, 8192L) == -1L
        }
        !readBuffer.exhausted()
    }

    override fun cancel(cause: Throwable?) {
        closedCause = cause
        endOfFile = true
        ignoreCacheFailure { source.close() }
    }
}

@OptIn(InternalAPI::class)
private class CachingChannel(
    private val upstream: ByteReadChannel,
    private val sink: Sink,
    private val maxSize: Long,
    private val expectedLength: Long?,
) : ByteReadChannel {
    override val readBuffer = Buffer()
    private val chunk = ByteArray(8192)
    private val writeMutex = Mutex()
    private var written = 0L

    @Volatile
    private var cacheWritable = true

    @Volatile
    private var canceled = false

    @Volatile
    private var reachedEnd = upstream.isClosedForRead && upstream.closedCause == null

    override val closedCause get() = upstream.closedCause
    override val isClosedForRead: Boolean
        get() {
            val exhausted = upstream.isClosedForRead && readBuffer.exhausted()
            if (exhausted && closedCause == null) reachedEnd = true
            return exhausted
        }

    // A Ktor receiver may still be copying into its own buffer when the consumer returns.
    // Stop writes and wait for any current file write before closing or replacing the entry.
    suspend fun finish(): Boolean = writeMutex.withLock {
        val complete = cacheWritable && !canceled && reachedEnd && closedCause == null &&
            (expectedLength == null || expectedLength == written)
        cacheWritable = false
        complete
    }

    override suspend fun awaitContent(min: Int): Boolean {
        while (readBuffer.size < min) {
            val count = upstream.readAvailable(chunk)
            upstream.closedCause?.let { throw it }
            if (count == -1) break
            readBuffer.write(chunk, 0, count)
            if (cacheWritable && !canceled) {
                withContext(Dispatchers.IO) {
                    writeMutex.withLock {
                        if (cacheWritable && !canceled) {
                            written += count
                            cacheWritable = written <= maxSize &&
                                ignoreCacheFailure { sink.write(chunk, 0, count) } != null
                        }
                    }
                }
            }
        }
        return !readBuffer.exhausted()
    }

    override fun cancel(cause: Throwable?) {
        canceled = true
        upstream.cancel(cause)
    }
}

private fun Source.readField(): String {
    val size = readInt()
    require(size in 0..1_048_576)
    return readString(size.toLong())
}

private fun Sink.writeField(value: String) {
    val bytes = value.encodeToByteArray()
    writeInt(bytes.size)
    write(bytes)
}

private inline fun <T> ignoreCacheFailure(block: () -> T): T? = try {
    block()
} catch (_: IOException) {
    null
} catch (_: IllegalArgumentException) {
    null
} catch (_: UnsupportedOperationException) {
    null
}
