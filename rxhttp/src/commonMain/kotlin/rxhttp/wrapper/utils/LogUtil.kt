package rxhttp.wrapper.utils

import io.ktor.client.request.HttpRequestBuilder
import kotlinx.coroutines.flow.MutableStateFlow
import kotlin.jvm.JvmStatic

private const val MAX_LOG_BYTES = 3 * 1024

internal data class DebugOptions(
    val enabled: Boolean = false,
    val segmentPrint: Boolean = false,
    val indentSpaces: Int = -1,
)

internal enum class LogLevel { DEBUG, INFO, ERROR, VERBOSE }

object LogUtil {
    private val debugOptions = MutableStateFlow(DebugOptions())

    @JvmStatic
    fun setDebug(debug: Boolean, segmentPrint: Boolean, indentSpaces: Int) {
        debugOptions.value = DebugOptions(debug, segmentPrint, indentSpaces)
    }

    @JvmStatic
    fun isDebug(): Boolean = options().enabled

    @JvmStatic
    fun isSegmentPrint(): Boolean = options().segmentPrint

    @JvmStatic
    fun log(message: String) {
        print(options(), LogLevel.ERROR, message)
    }

    @JvmStatic
    fun log(throwable: Throwable) {
        logCall(null, throwable)
    }

    @JvmStatic
    fun log(message: String, throwable: Throwable) {
        val options = options()
        if (!options.enabled) return
        print(options, LogLevel.ERROR, message)
        printThrowable(options, throwable)
    }

    @JvmStatic
    fun logCall(request: HttpRequestBuilder?, throwable: Throwable) {
        val options = options()
        if (!options.enabled) return
        printThrowable(options, throwable, request?.url?.buildString())
    }

    internal fun options(): DebugOptions = debugOptions.value

    internal fun print(options: DebugOptions, priority: LogLevel, text: String) {
        if (options.enabled) writePlatformLog(options, priority, text)
    }

    private fun printThrowable(options: DebugOptions, throwable: Throwable, url: String? = null) {
        throwable.stackTraceToString().lineSequence().forEachIndexed { index, line ->
            val message = if (index == 0 && url != null) "$line, $url" else line
            if (message.isNotEmpty()) print(options, LogLevel.ERROR, message)
        }
    }
}

internal expect fun writePlatformLog(options: DebugOptions, priority: LogLevel, text: String)

internal fun forEachLogPart(
    text: String,
    segmentPrint: Boolean,
    priority: LogLevel,
    emit: (LogLevel, String) -> Unit,
) {
    var start = 0
    var position = 0
    var byteCount = 0
    var segment = 0
    while (position < text.length) {
        val character = text[position]
        val surrogatePair = character.isHighSurrogate() &&
            position + 1 < text.length && text[position + 1].isLowSurrogate()
        val bytes = when {
            surrogatePair -> 4
            character.code <= 0x7f -> 1
            character.code <= 0x7ff -> 2
            else -> 3
        }
        if (byteCount + bytes > MAX_LOG_BYTES) {
            emit(priority, text.substring(start, position))
            if (!segmentPrint) return
            segment++
            emit(LogLevel.VERBOSE, "<---------------------------------- Segment $segment ---------------------------------->")
            start = position
            byteCount = 0
        }
        byteCount += bytes
        position += if (surrogatePair) 2 else 1
    }
    if (start < text.length) emit(priority, text.substring(start))
}
