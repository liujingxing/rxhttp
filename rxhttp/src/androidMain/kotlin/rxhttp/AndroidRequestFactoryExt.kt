package rxhttp

import android.content.Context
import android.net.Uri
import rxhttp.wrapper.RequestFactory
import rxhttp.wrapper.callback.UriOutputStreamFactory

/**
 * - Author: liujingxing
 * - Date: 2026-12-11 18:04:21 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */

// 创建等待下载完成后返回目标的调用。
fun RequestFactory.toDownloadAwait(context: Context, uri: Uri, append: Boolean = false) =
    toDownloadAwait(UriOutputStreamFactory(context, uri), append)

// 创建按收集触发的下载流。
fun RequestFactory.toDownloadFlow(context: Context, uri: Uri, append: Boolean = false) =
    toDownloadFlow(UriOutputStreamFactory(context, uri), append)
