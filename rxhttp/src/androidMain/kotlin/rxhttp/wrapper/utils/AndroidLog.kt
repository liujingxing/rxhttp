package rxhttp.wrapper.utils

import android.os.Build
import android.util.Log

/**
 * - Author: liujingxing
 * - Date: 2026-12-11 18:04:21 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */

// 将公共日志级别和文本交给平台输出。
internal actual fun writePlatformLog(options: DebugOptions, priority: LogLevel, text: String) {
    // 本地 JVM 桩没有可用的 Logcat。
    if (Build.VERSION.SDK_INT == 0) {
        println("RxHttp: $text")
        return
    }
    forEachLogPart(text, options.segmentPrint, priority) { level, part ->
        // 将公共日志级别映射到系统优先级。
        val logcatPriority = when (level) {
            LogLevel.DEBUG -> Log.DEBUG
            LogLevel.INFO -> Log.INFO
            LogLevel.ERROR -> Log.ERROR
            LogLevel.VERBOSE -> Log.VERBOSE
        }
        Log.println(logcatPriority, "RxHttp", part)
    }
}
