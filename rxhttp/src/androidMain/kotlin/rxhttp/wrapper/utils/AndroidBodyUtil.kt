package rxhttp.wrapper.utils

import android.content.Context
import android.net.Uri
import io.ktor.http.ContentType

/**
 * - Author: liujingxing
 * - Date: 2026-12-11 18:04:21 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
object AndroidBodyUtil {
    // 从内容提供器或文件名推断上传类型。
    @JvmStatic
    fun getMediaTypeByUri(context: Context, uri: Uri): ContentType? =
        context.contentResolver.getType(uri)?.let(ContentType::parse)
            ?: BuildUtil.getMediaType(uri.displayName(context))
}
