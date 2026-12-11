package rxhttp.wrapper.utils

import android.os.Build
import android.util.Log

internal actual fun writePlatformLog(options: DebugOptions, priority: LogLevel, text: String) {
    if (Build.VERSION.SDK_INT == 0) {
        println("RxHttp: $text")
        return
    }
    forEachLogPart(text, options.segmentPrint, priority) { level, part ->
        val logcatPriority = when (level) {
            LogLevel.DEBUG -> Log.DEBUG
            LogLevel.INFO -> Log.INFO
            LogLevel.ERROR -> Log.ERROR
            LogLevel.VERBOSE -> Log.VERBOSE
        }
        Log.println(logcatPriority, "RxHttp", part)
    }
}
