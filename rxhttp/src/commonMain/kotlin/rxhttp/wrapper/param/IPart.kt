package rxhttp.wrapper.param

import io.ktor.http.content.PartData

/**
 * - Author: liujingxing
 * - Date: 2026-12-11 18:04:21 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
interface IPart<P : Param<P>> {
    // 将独立分片加入上传表单。
    fun addPart(part: PartData): P
}
