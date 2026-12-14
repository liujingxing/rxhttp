package rxhttp.wrapper.param

import io.ktor.http.Headers
import io.ktor.http.HeadersBuilder

/**
 * - Author: liujingxing
 * - Date: 2026-12-11 18:04:21 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
interface IHeaders<P : Param<P>> {
    val headers: Headers
    val headersBuilder: HeadersBuilder
    // 用指定构造器的当前内容替换所有请求头。
    fun setHeadersBuilder(builder: HeadersBuilder): P
    // 读取指定请求头。
    fun getHeader(key: String): String?
    // 追加请求头并保留已有值。
    fun addHeader(key: String, value: String): P
    // 追加请求头并保留已有值。
    fun addHeader(line: String): P
    // 批量追加请求头。
    fun addAllHeader(map: Map<String, String>): P
    // 批量追加请求头。
    fun addAllHeader(headers: Headers): P
    // 替换同名请求头。
    fun setHeader(key: String, value: String): P
    // 批量覆盖指定的请求头。
    fun setAllHeader(map: Map<String, String>): P
    // 删除指定名称的所有请求头。
    fun removeAllHeader(key: String): P
    // 从指定字节开始读取到末尾。
    fun setRangeHeader(startIndex: Long): P
    // 指定起止字节，终点无效时读取到末尾。
    fun setRangeHeader(startIndex: Long, endIndex: Long): P
}
