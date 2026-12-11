package rxhttp.wrapper.param

import okhttp3.MultipartBody.Part

interface IPart<P : Param<P>> {
    fun addPart(part: Part): P
}
