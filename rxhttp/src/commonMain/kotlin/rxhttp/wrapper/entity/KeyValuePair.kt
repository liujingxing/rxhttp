package rxhttp.wrapper.entity

import kotlin.jvm.JvmOverloads

data class KeyValuePair @JvmOverloads constructor(
    val key: String,
    val value: Any?,
    val isEncoded: Boolean = false,
)
