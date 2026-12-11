package rxhttp.wrapper.parse

import okhttp3.Response
import java.io.IOException

fun interface Parser<T> {
    @Throws(IOException::class)
    fun onParse(response: Response): T
}
