package rxhttp.wrapper.exception

import kotlinx.io.IOException

class CacheReadFailedException(message: String) : IOException(message)
