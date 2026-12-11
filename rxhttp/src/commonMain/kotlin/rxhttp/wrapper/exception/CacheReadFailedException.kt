package rxhttp.wrapper.exception

import java.io.IOException

open class CacheReadFailedException(message: String?) : IOException(message)
