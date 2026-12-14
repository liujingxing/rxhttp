package rxhttp.wrapper.param

import io.ktor.http.HttpMethod
import rxhttp.wrapper.callback.ProgressCallback

/**
 * - Author: liujingxing
 * - Date: 2026-12-11 18:04:21 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
abstract class AbstractBodyParam<P : AbstractBodyParam<P>>(url: String, method: HttpMethod) :
    Param<P>(url, method) {
    // 设置进度采样间隔及通知对象。
    fun setProgressCallback(minPeriod: Int, callback: ProgressCallback): P =
        self().also { uploadProgress = minPeriod to callback }
}
