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
import io.ktor.http.isSuccess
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
import kotlinx.coroutines.job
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

/**
 * - Author: liujingxing
 * - Date: 2026-12-11 18:04:21 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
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

    // 统计已提交缓存文件的总大小。
    suspend fun size(): Long = withContext(Dispatchers.IO) {
        mutex.withLock { entries().sumOf { it.second } }
    }

    // 使指定键的缓存失效。
    suspend fun remove(key: String) = withContext(Dispatchers.IO) {
        mutex.withLock {
            generation++
            val entry = pathFor(key)
            SystemFileSystem.delete(entry, mustExist = false)
            accessTimes.remove(entry)
            Unit
        }
    }

    // 清除全部缓存并使在途旧写入失效。
    suspend fun removeAll() = withContext(Dispatchers.IO) {
        mutex.withLock {
            generation++
            for ((path, _) in entries()) SystemFileSystem.delete(path, mustExist = false)
            accessTimes.clear()
        }
    }

    // 按策略协调命中、回源和网络失败回退。
    internal suspend fun load(
        strategy: CacheStrategy,
        key: String,
        request: HttpRequestBuilder,
        client: HttpClient,
        network: suspend () -> HttpResponse,
    ): HttpResponse {
        val mode = strategy.cacheMode
        // 纯网络模式绕过缓存读写。
        if (mode == CacheMode.ONLY_NETWORK) return network()
        val path = pathFor(key)
        // 按当前键和有效期查找可用副本。
        suspend fun cached(): CachedResponse? = read(path, strategy.cacheValidTime)
        // 缓存优先策略先尝试有效副本。
        if (mode == CacheMode.ONLY_CACHE || mode == CacheMode.READ_CACHE_FAILED_REQUEST_NETWORK) {
            cached()?.let { return it.open(client, request) }
            // 仅缓存模式未命中时禁止回源。
            if (mode == CacheMode.ONLY_CACHE) throw CacheReadFailedException("Cache read failed")
        }
        val response = try {
            network()
        } catch (failure: IOException) {
            currentCoroutineContext().ensureActive()
            // 仅在尚未收到响应的网络失败时允许回退。
            if (mode == CacheMode.REQUEST_NETWORK_FAILED_READ_CACHE) {
                cached()?.let { return it.open(client, request) }
            }
            throw failure
        }
        // 非成功响应交给调用方处理，既不写入错误条目也不覆盖成功副本。
        if (!response.status.isSuccess()) return response
        // 分段数据不能替换完整缓存。
        if (request.headers[HttpHeaders.Range] == null && response.status == HttpStatusCode.PartialContent) return response
        return write(path, response)
    }

    // 校验缓存时间并读取响应元数据。
    private suspend fun read(path: Path, maxAgeMillis: Long): CachedResponse? =
        withContext(NonCancellable + Dispatchers.IO) {
            mutex.withLock {
                val source = ignoreCacheFailure { SystemFileSystem.source(path).buffered() }
                    // 无法打开条目时按未命中处理。
                    ?: return@withLock null
                val cached = ignoreCacheFailure {
                    val receivedAt = source.readLong()
                    // 永久有效的条目跳过时效检查。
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
                // 未移交给缓存响应的源由读取方关闭。
                if (cached == null) ignoreCacheFailure { source.close() }
                else accessTimes[path] = clock()
                cached
            }
        }

    // 将网络正文同步写入临时文件，完整消费后提交。
    @OptIn(ExperimentalUuidApi::class)
    private suspend fun write(path: Path, response: HttpResponse): HttpResponse {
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
        // 无法创建缓存时继续消费网络结果。
        } ?: return response
        val expectedLength = response.contentLength()?.takeIf {
            it >= 0 && response.request.method != HttpMethod.Head &&
                response.status.value !in setOf(204, 205, 304) &&
                response.headers[HttpHeaders.ContentEncoding] == null
        }
        val channel = CachingChannel(response.rawBodyChannel, sink, maxSize, expectedLength) {
            mutex.withLock {
                ignoreCacheFailure {
                    sink.close()
                    // 写入期间发生清理或失效时禁止恢复旧数据。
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
        // Ktor 在读取结束或取消后关闭响应任务，丢弃未提交的临时文件。
        response.coroutineContext.job.invokeOnCompletion {
            channel.discard()
            ignoreCacheFailure { SystemFileSystem.delete(temporary, mustExist = false) }
        }
        channel.commitIfComplete()
        return response.withContent(channel)
    }

    // 列出可参与容量统计的缓存文件。
    private fun entries(): List<Pair<Path, Long>> {
        // 尚未创建目录时缓存为空。
        if (!SystemFileSystem.exists(directory)) return emptyList()
        return SystemFileSystem.list(directory).mapNotNull { path ->
            // 跳过临时文件和无关条目。
            if (!path.name.endsWith(".entry")) return@mapNotNull null
            SystemFileSystem.metadataOrNull(path)?.takeIf { it.isRegularFile }?.let { path to it.size }
        }
    }

    // 逐项释放空间直到满足容量限制。
    private fun trim() {
        val entries = entries()
        var size = entries.sumOf { it.second }
        // 容量未超限时无需淘汰。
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
            // 释放足够空间后保留其余条目。
            if (size <= maxSize) break
        }
    }

    // 将缓存键映射到存储目录内的路径。
    private fun pathFor(key: String): Path =
        Path(directory, "${sha1(key.encodeToByteArray()).toHexString()}.entry")
}

private class CachedResponse(
    private val status: HttpStatusCode,
    private val headers: Headers,
    private val stream: CachedChannel,
) {
    // 缓存命中也交由 Ktor 在响应结束时关闭输入流。
    suspend fun open(client: HttpClient, request: HttpRequestBuilder): HttpResponse {
        try {
            currentCoroutineContext().ensureActive()
            val response = cacheResponse(client, request, status, headers, stream)
            response.coroutineContext.job.invokeOnCompletion { stream.cancel(it) }
            return response
        } catch (failure: Throwable) {
            stream.cancel(failure)
            throw failure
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

    // 等待通道提供指定数量的数据或到达末尾。
    override suspend fun awaitContent(min: Int): Boolean = withContext(Dispatchers.IO) {
        closedCause?.let { throw it }
        while (!endOfFile && readBuffer.size < min) {
            endOfFile = source.readAtMostTo(readBuffer, 8192L) == -1L
        }
        !readBuffer.exhausted()
    }

    // 关闭缓存通道并释放关联资源。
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
    private val commit: suspend () -> Unit,
) : ByteReadChannel {
    override val readBuffer = Buffer()
    private val chunk = ByteArray(8192)
    private val writeMutex = Mutex()
    private var written = 0L

    @Volatile
    private var cacheWritable = true

    @Volatile
    private var canceled = false

    override val closedCause get() = upstream.closedCause
    override val isClosedForRead get() = upstream.isClosedForRead && readBuffer.exhausted()

    // 源正文已完整复制到磁盘才发布缓存，后续解析无需重复读流。
    suspend fun commitIfComplete() {
        // 只处理正常读到末尾且仍允许写入的响应。
        if (!cacheWritable || canceled || !upstream.isClosedForRead || closedCause != null) return
        withContext(Dispatchers.IO) {
            writeMutex.withLock {
                // 加锁后复查写入状态，已知长度时还要核对实际字节数。
                if (cacheWritable && !canceled && (expectedLength == null || expectedLength == written)) {
                    cacheWritable = false
                    commit()
                }
            }
        }
    }

    // 正文提前关闭时停止并释放临时文件。
    fun discard() {
        canceled = true
        ignoreCacheFailure { sink.close() }
    }

    // 等待通道提供指定数量的数据或到达末尾。
    override suspend fun awaitContent(min: Int): Boolean {
        while (readBuffer.size < min) {
            val count = upstream.readAvailable(chunk)
            upstream.closedCause?.let { throw it }
            // 源已耗尽，结束本轮复制。
            if (count == -1) break
            readBuffer.write(chunk, 0, count)
            // 写入失败或取消后停止复制到缓存。
            if (cacheWritable && !canceled) {
                withContext(Dispatchers.IO) {
                    writeMutex.withLock {
                        // 取消的请求不能继续更新缓存。
                        if (cacheWritable && !canceled) {
                            written += count
                            cacheWritable = written <= maxSize &&
                                ignoreCacheFailure { sink.write(chunk, 0, count) } != null
                        }
                    }
                }
            }
        }
        commitIfComplete()
        return !readBuffer.exhausted()
    }

    // 关闭缓存通道并释放关联资源。
    override fun cancel(cause: Throwable?) {
        canceled = true
        upstream.cancel(cause)
    }
}

// 按存储格式读出一个缓存字段。
private fun Source.readField(): String {
    val size = readInt()
    require(size in 0..1_048_576)
    return readString(size.toLong())
}

// 将字段长度与内容一起写入缓存。
private fun Sink.writeField(value: String) {
    val bytes = value.encodeToByteArray()
    writeInt(bytes.size)
    write(bytes)
}

// 隔离可恢复的缓存错误，保留请求本身的结果。
private inline fun <T> ignoreCacheFailure(block: () -> T): T? = try {
    block()
} catch (_: IOException) {
    null
} catch (_: IllegalArgumentException) {
    null
} catch (_: UnsupportedOperationException) {
    null
}
