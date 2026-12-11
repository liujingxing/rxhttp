package rxhttp.wrapper.callback

import java.io.IOException

fun interface Function<T, R> {
    @Throws(IOException::class)
    fun apply(t: T): R
}
