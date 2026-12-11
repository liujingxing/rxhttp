package rxhttp.wrapper.param

abstract class Param<P : Param<P>> : IParam<P>, IHeaders<P>, ICache<P>, IRequest {
    companion object {
        @JvmField
        var DATA_DECRYPT: String? = "data-decrypt"

        @JvmStatic
        fun get(url: String): NoBodyParam = NoBodyParam(url, Method.GET)

        @JvmStatic
        fun head(url: String): NoBodyParam = NoBodyParam(url, Method.HEAD)

        @JvmStatic
        fun postBody(url: String): BodyParam = BodyParam(url, Method.POST)

        @JvmStatic
        fun putBody(url: String): BodyParam = BodyParam(url, Method.PUT)

        @JvmStatic
        fun patchBody(url: String): BodyParam = BodyParam(url, Method.PATCH)

        @JvmStatic
        fun deleteBody(url: String): BodyParam = BodyParam(url, Method.DELETE)

        @JvmStatic
        fun postForm(url: String): FormParam = FormParam(url, Method.POST)

        @JvmStatic
        fun putForm(url: String): FormParam = FormParam(url, Method.PUT)

        @JvmStatic
        fun patchForm(url: String): FormParam = FormParam(url, Method.PATCH)

        @JvmStatic
        fun deleteForm(url: String): FormParam = FormParam(url, Method.DELETE)

        @JvmStatic
        fun postJson(url: String): JsonParam = JsonParam(url, Method.POST)

        @JvmStatic
        fun putJson(url: String): JsonParam = JsonParam(url, Method.PUT)

        @JvmStatic
        fun patchJson(url: String): JsonParam = JsonParam(url, Method.PATCH)

        @JvmStatic
        fun deleteJson(url: String): JsonParam = JsonParam(url, Method.DELETE)

        @JvmStatic
        fun postJsonArray(url: String): JsonArrayParam = JsonArrayParam(url, Method.POST)

        @JvmStatic
        fun putJsonArray(url: String): JsonArrayParam = JsonArrayParam(url, Method.PUT)

        @JvmStatic
        fun patchJsonArray(url: String): JsonArrayParam = JsonArrayParam(url, Method.PATCH)

        @JvmStatic
        fun deleteJsonArray(url: String): JsonArrayParam = JsonArrayParam(url, Method.DELETE)
    }
}
