package rxhttp.wrapper.callback

import android.content.Context
import android.net.Uri
import io.ktor.client.statement.HttpResponse
import kotlinx.io.asSink
import kotlinx.io.buffered
import rxhttp.wrapper.utils.length
import java.io.FileNotFoundException

/**
 * - Author: liujingxing
 * - Date: 2026-12-11 18:04:21 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
abstract class UriFactory(val context: Context) : OutputStreamFactory<Uri>() {
    // 向媒体库登记新下载的文件。
    @Throws(java.io.IOException::class)
    abstract fun insert(response: HttpResponse): Uri

    // 查找可复用的媒体记录。
    open fun query(): Uri? = null

    // 获取可用于续传的已有字节数。
    override fun offsetSize(): Long = query().length(context)

    // 根据追加或覆盖模式打开下载目标。
    final override fun openOutputStream(response: HttpResponse, append: Boolean): DownloadSink<Uri> =
        openUri(context, insert(response), append)
}

class UriOutputStreamFactory(private val context: Context, private val uri: Uri) : OutputStreamFactory<Uri>() {
    // 获取可用于续传的已有字节数。
    override fun offsetSize(): Long = uri.length(context)

    // 根据追加或覆盖模式打开下载目标。
    override fun openOutputStream(response: HttpResponse, append: Boolean): DownloadSink<Uri> =
        openUri(context, uri, append)
}

// 打开媒体写入流，无法写入时报告失败。
private fun openUri(context: Context, uri: Uri, append: Boolean): DownloadSink<Uri> {
    // 提供器拒绝打开时立即报告写入失败。
    val stream = context.contentResolver.openOutputStream(uri, if (append) "wa" else "wt")
        ?: throw FileNotFoundException("Could not open $uri for writing")
    return DownloadSink(uri, stream.asSink().buffered())
}
