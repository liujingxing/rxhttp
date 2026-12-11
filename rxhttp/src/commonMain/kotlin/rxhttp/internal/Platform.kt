package rxhttp.internal

import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.cookies.HttpCookies
import rxhttp.wrapper.callback.IConverter

internal expect fun createDefaultClient(): HttpClient
internal expect fun defaultConverter(): IConverter
internal expect fun supportsConnectTimeout(client: HttpClient): Boolean

internal fun HttpClientConfig<*>.configureRxHttp() {
    expectSuccess = false
    install(HttpTimeout)
    install(HttpCookies)
}
