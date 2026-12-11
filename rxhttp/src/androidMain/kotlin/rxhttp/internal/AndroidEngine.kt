package rxhttp.internal

import io.ktor.client.HttpClient
import io.ktor.client.engine.android.Android

internal actual fun createDefaultClient(): HttpClient = HttpClient(Android) { configureRxHttp() }
