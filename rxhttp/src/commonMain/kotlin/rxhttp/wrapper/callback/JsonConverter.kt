package rxhttp.wrapper.callback

import okhttp3.MediaType.Companion.toMediaType

interface JsonConverter : IConverter {
    companion object {
        @JvmField
        val MEDIA_TYPE = "application/json; charset=UTF-8".toMediaType()
    }
}
