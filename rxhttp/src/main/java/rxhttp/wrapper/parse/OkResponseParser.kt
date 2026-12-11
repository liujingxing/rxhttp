package rxhttp.wrapper.parse

import okhttp3.Response
import rxhttp.wrapper.OkHttpCompat
import rxhttp.wrapper.entity.EmptyResponseBody
import rxhttp.wrapper.entity.OkResponse
import java.io.IOException

open class OkResponseParser<T>(@JvmField val parser: Parser<out T>) : Parser<OkResponse<T>> {
    @Throws(IOException::class)
    override fun onParse(response: Response): OkResponse<T> {
        val rawBody = response.body
        val emptyResponse = response.newBuilder()
            .body(EmptyResponseBody(rawBody.contentType(), rawBody.contentLength()))
            .build()
        if (!emptyResponse.isSuccessful) {
            try {
                return OkResponse.error(OkHttpCompat.buffer(rawBody), emptyResponse)
            } finally {
                rawBody.close()
            }
        }
        if (emptyResponse.code == 204 || emptyResponse.code == 205) {
            rawBody.close()
            return OkResponse.success(null, emptyResponse)
        }
        return OkResponse.success(parser.onParse(response), emptyResponse)
    }
}
