package rxhttp

import io.ktor.client.HttpClient
import rxhttp.internal.createDefaultClient
import rxhttp.wrapper.callback.Consumer
import rxhttp.wrapper.param.Param
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlin.jvm.JvmStatic

/**
 * - Author: liujingxing
 * - Date: 2026-12-11 18:04:21 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
class RxHttpPlugins private constructor() {
    private val config = MutableStateFlow(Config())

    private data class Config(
        val client: HttpClient? = null,
        val assembly: Consumer<in Param<*>>? = null,
    )

    // 注册请求发出前的公共参数装配回调。
    fun setOnParamAssembly(assembly: Consumer<in Param<*>>?): RxHttpPlugins = apply {
        config.update { it.copy(assembly = assembly) }
    }

    companion object {
        private val plugins = RxHttpPlugins()

        // 初始化全局客户端及其请求配置。
        @JvmStatic
        fun init(client: HttpClient): RxHttpPlugins = plugins.apply {
            config.update { it.copy(client = client) }
        }

        // 检查全局客户端是否已就绪。
        @JvmStatic
        fun isInit(): Boolean = plugins.config.value.client != null

        // 获取用于发送请求的客户端。
        @JvmStatic
        fun getHttpClient(): HttpClient {
            var current = plugins.config.value
            current.client?.let { return it }
            val client = createDefaultClient()
            do {
                // 仅在配置仍为当前快照时提交，否则重新读取。
                if (plugins.config.compareAndSet(current, current.copy(client = client))) return client
                current = plugins.config.value
            } while (current.client == null)
            client.close()
            return checkNotNull(current.client)
        }

        // 在请求允许时应用全局参数回调。
        @JvmStatic
        fun onParamAssembly(source: Param<*>) {
            // 允许单个请求跳过全局装配。
            if (source.isAssemblyEnabled()) plugins.config.value.assembly?.accept(source)
        }
    }
}
