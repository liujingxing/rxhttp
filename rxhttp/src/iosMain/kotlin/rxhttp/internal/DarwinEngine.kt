package rxhttp.internal

import io.ktor.client.HttpClient
import io.ktor.client.engine.darwin.Darwin
import rxhttp.wrapper.callback.IConverter
import rxhttp.wrapper.converter.KotlinxJsonConverter

internal actual fun createDefaultClient(): HttpClient = HttpClient(Darwin) { configureRxHttp() }
internal actual fun defaultConverter(): IConverter = KotlinxJsonConverter()
internal actual fun supportsConnectTimeout(client: HttpClient): Boolean = false
