package rxhttp

import android.os.Build
import android.util.Log
import rxhttp.wrapper.utils.LogUtil
import java.io.PrintWriter
import java.io.StringWriter

open class Platform private constructor() {
    companion object {
        private val platform = findPlatform()

        @JvmStatic fun get(): Platform = platform

        private fun findPlatform(): Platform {
            try {
                Class.forName("android.os.Build")
                if (Build.VERSION.SDK_INT != 0) return Android()
            } catch (ignored: ClassNotFoundException) {
            }
            return Platform()
        }
    }

    open fun isAndroid() = false
    open fun sdkLessThan(api: Int) = false
    open fun logi(tag: String, message: String) = System.out.println("$tag: $message")
    open fun logd(tag: String, message: String) = System.out.println("$tag: $message")
    open fun loge(tag: String, message: String) = System.out.println("$tag: $message")

    open fun loge(tag: String, message: String, e: Throwable) {
        System.err.println("$tag: $message")
        e.printStackTrace()
    }

    open fun loge(tag: String, e: Throwable) = e.printStackTrace()

    internal class Android : Platform() {
        override fun isAndroid() = true
        override fun sdkLessThan(api: Int) = Build.VERSION.SDK_INT < api
        override fun logi(tag: String, message: String) = log(Log.INFO, tag, message)
        override fun logd(tag: String, message: String) = log(Log.DEBUG, tag, message)
        override fun loge(tag: String, message: String) = log(Log.ERROR, tag, message)

        override fun loge(tag: String, message: String, e: Throwable) {
            log(Log.ERROR, tag, message)
            printThrowable(e, tag)
        }

        override fun loge(tag: String, e: Throwable) = printThrowable(e, tag)

        private fun log(priority: Int, tag: String, message: String) {
            val size = 3 * 1024
            var i = 0
            var content = message
            val charset = java.nio.charset.Charset.defaultCharset()
            while (content.toByteArray(charset).size > size) {
                val part = String(content.toByteArray(charset), 0, size, charset).dropLast(1)
                Log.println(priority, tag, part)
                if (!LogUtil.isSegmentPrint()) return
                Log.v(tag, "<---------------------------------- Segment " + (++i) + " ---------------------------------->")
                content = content.substring(part.length)
            }
            if (content.isNotEmpty()) Log.println(priority, tag, content)
        }

        private fun printThrowable(ex: Throwable, tag: String) {
            val sw = StringWriter()
            val pw = PrintWriter(sw)
            ex.printStackTrace(pw)
            pw.flush()
            val s = sw.toString()
            var position = 0
            while (position < s.length) {
                var index = s.indexOf('\n', position)
                if (index == -1) index = s.length
                log(Log.ERROR, tag, s.substring(position, index))
                position = index + 1
            }
        }
    }
}
