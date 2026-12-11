package rxhttp.wrapper.param

import okhttp3.Headers

@Suppress("UNCHECKED_CAST")
interface IHeaders<P : Param<P>> {
    fun getHeaders(): Headers?
    fun getHeadersBuilder(): Headers.Builder
    fun setHeadersBuilder(builder: Headers.Builder?): P
    fun getHeader(key: String): String? = getHeadersBuilder()[key]

    fun addHeader(key: String?, value: String): P {
        getHeadersBuilder().add(key!!, value)
        return this as P
    }

    fun addNonAsciiHeader(key: String, value: String): P {
        getHeadersBuilder().addUnsafeNonAscii(key, value)
        return this as P
    }

    fun setNonAsciiHeader(key: String, value: String): P {
        val builder = getHeadersBuilder()
        builder.removeAll(key)
        builder.addUnsafeNonAscii(key, value)
        return this as P
    }

    fun addHeader(line: String): P {
        getHeadersBuilder().add(line)
        return this as P
    }

    fun addAllHeader(headers: Map<String, String>): P {
        for ((key, value) in headers) addHeader(key, value)
        return this as P
    }

    fun addAllHeader(headers: Headers): P {
        getHeadersBuilder().addAll(headers)
        return this as P
    }

    fun setHeader(key: String, value: String): P {
        getHeadersBuilder().set(key, value)
        return this as P
    }

    fun setAllHeader(headers: Map<String, String>): P {
        for ((key, value) in headers) setHeader(key, value)
        return this as P
    }

    fun removeAllHeader(key: String): P {
        getHeadersBuilder().removeAll(key)
        return this as P
    }

    fun setRangeHeader(startIndex: Long): P = setRangeHeader(startIndex, -1)

    fun setRangeHeader(startIndex: Long, endIndex: Long): P {
        var header = "bytes=$startIndex-"
        if (endIndex >= startIndex && endIndex >= 0) header += endIndex
        return addHeader("Range", header)
    }
}
