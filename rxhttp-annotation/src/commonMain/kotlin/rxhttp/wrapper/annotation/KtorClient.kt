package rxhttp.wrapper.annotation

/**
 * Selects a Ktor client for a generated request builder.
 *
 * - Author: liujingxing
 * - Date: 2026-12-11 18:04:21 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
@Target(AnnotationTarget.FIELD)
@Retention(AnnotationRetention.BINARY)
annotation class KtorClient(val name: String = "", val className: String = "")
