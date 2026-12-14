package rxhttp.wrapper.annotation

/**
 * - Author: liujingxing
 * - Date: 2026-12-11 18:04:21 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
@Target(AnnotationTarget.FIELD)
@Retention(AnnotationRetention.BINARY)
annotation class Domain(val name: String = "", val className: String = "")

@Target(AnnotationTarget.FIELD)
@Retention(AnnotationRetention.BINARY)
annotation class DefaultDomain
