package rxhttp.wrapper.`param`

import rxhttp.toAwait
import rxhttp.toFlow
import rxhttp.wrapper.CallFactory
import rxhttp.wrapper.coroutines.CallAwait
import rxhttp.wrapper.coroutines.CallFlow
import rxhttp.wrapper.utils.javaTypeOf

public inline fun <reified T> CallFactory.toAwaitResponse(): CallAwait<T> = toAwait(BaseRxHttp.wrapResponseParser(javaTypeOf<T>()))

public inline fun <reified T> CallFactory.toFlowResponse(): CallFlow<T> = toFlow(BaseRxHttp.wrapResponseParser(javaTypeOf<T>()))
