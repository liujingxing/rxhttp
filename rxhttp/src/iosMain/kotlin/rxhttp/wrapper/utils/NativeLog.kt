package rxhttp.wrapper.utils

internal actual fun writePlatformLog(options: DebugOptions, priority: LogLevel, text: String) {
    println("RxHttp: $text")
}
