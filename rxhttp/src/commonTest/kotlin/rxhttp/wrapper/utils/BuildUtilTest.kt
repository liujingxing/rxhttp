package rxhttp.wrapper.utils

import io.ktor.http.content.OutgoingContent
import io.ktor.http.content.PartData
import io.ktor.utils.io.ByteWriteChannel
import io.ktor.utils.io.readAvailable
import io.ktor.utils.io.writeFully
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/**
 * - Author: liujingxing
 * - Date: 2026-12-11 18:04:21 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
class BuildUtilTest {
    // 检查分片按需启动及取消后的资源回收。
    @Test
    fun multipartProducerStartsOnReadAndClosesWhenThePartIsCanceled() = runTest {
        val opened = CompletableDeferred<Unit>()
        val closed = CompletableDeferred<Unit>()
        val part = BuildUtil.part(object : OutgoingContent.WriteChannelContent() {
            // 将请求体内容写入发送通道。
            override suspend fun writeTo(channel: ByteWriteChannel) {
                opened.complete(Unit)
                try {
                    channel.writeFully(byteArrayOf(42))
                    awaitCancellation()
                } finally {
                    closed.complete(Unit)
                }
            }
        }) as PartData.BinaryChannelItem

        val channel = part.provider()
        assertFalse(opened.isCompleted)
        val result = ByteArray(1)
        assertEquals(1, channel.readAvailable(result))
        assertEquals(42, result.single().toInt())
        channel.cancel(IOException("outbound stream closed"))
        closed.await()
    }
}
