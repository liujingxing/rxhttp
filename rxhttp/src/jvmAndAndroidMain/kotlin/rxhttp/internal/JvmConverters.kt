package rxhttp.internal

import io.ktor.client.HttpClient
import rxhttp.wrapper.callback.IConverter
import rxhttp.wrapper.converter.GsonConverter

internal actual fun defaultConverter(): IConverter = GsonConverter.create()
internal actual fun supportsConnectTimeout(client: HttpClient): Boolean = true
