package rxhttp.wrapper.param

import okhttp3.RequestBody
import rxhttp.wrapper.callback.ProgressCallback
import rxhttp.wrapper.callback.ProgressCallbackHelper
import rxhttp.wrapper.progress.ProgressRequestBody

abstract class AbstractBodyParam<P : AbstractBodyParam<P>>(url: String, method: Method) :
    AbstractParam<P>(url, method) {
    private var callback: ProgressCallbackHelper? = null

    final override fun buildRequestBody(): RequestBody {
        val body = getRequestBody()
        return if (callback != null) ProgressRequestBody(body, callback!!) else body
    }

    fun setProgressCallback(minPeriod: Int, callback: ProgressCallback): P {
        this.callback = ProgressCallbackHelper(minPeriod, callback)
        return self()
    }
}
