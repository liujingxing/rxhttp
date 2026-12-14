package rxhttp.wrapper.param

import io.ktor.http.CacheControl
import io.ktor.util.AttributeKey

/**
 * - Author: liujingxing
 * - Date: 2026-12-11 18:04:21 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
interface IParam<P : Param<P>> {
    // 按当前参数类型接收字段并保留链式调用。
    fun add(key: String, value: Any?): P
    // 批量合并输入中的有效字段。
    fun addAll(map: Map<String, *>): P
    // 替换请求地址。
    fun setUrl(url: String): P
    // 登记需要编码的路径占位符。
    fun addPath(name: String, value: Any): P
    // 登记已经转义的路径片段。
    fun addEncodedPath(name: String, value: Any): P
    // 添加查询参数，保留同名项。
    fun addQuery(key: String, value: Any?): P
    // 追加已编码的查询参数。
    fun addEncodedQuery(key: String, value: Any?): P
    // 删除指定名称的全部查询项。
    fun removeAllQuery(key: String): P
    // 替换同名查询项。
    fun setQuery(key: String, value: Any?): P
    // 用预编码参数替换同名查询项。
    fun setEncodedQuery(key: String, value: Any?): P
    // 批量追加查询参数。
    fun addAllQuery(key: String, values: List<*>?): P
    // 批量合并已编码查询项。
    fun addAllEncodedQuery(key: String, values: List<*>?): P
    // 批量追加查询参数。
    fun addAllQuery(map: Map<String, *>): P
    // 批量合并已编码查询项。
    fun addAllEncodedQuery(map: Map<String, *>): P
    // 设置缓存控制头，空配置移除旧值。
    fun cacheControl(value: String): P
    // 设置缓存控制头，空配置移除旧值。
    fun cacheControl(value: CacheControl): P
    // 设置 Ktor 请求属性，传入空值时移除。
    fun <T : Any> attribute(key: AttributeKey<T>, value: T?): P
    // 控制当前请求是否参与公共参数装配。
    fun setAssemblyEnabled(enabled: Boolean): P
    // 查询本次请求是否允许公共参数装配。
    fun isAssemblyEnabled(): Boolean
}
