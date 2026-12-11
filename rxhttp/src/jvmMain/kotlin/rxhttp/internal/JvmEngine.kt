package rxhttp.internal

import io.ktor.client.HttpClient
import io.ktor.client.engine.apache5.Apache5

internal actual fun createDefaultClient(): HttpClient = HttpClient(Apache5) { configureRxHttp() }
