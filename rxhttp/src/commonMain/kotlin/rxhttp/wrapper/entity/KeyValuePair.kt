package rxhttp.wrapper.entity

open class KeyValuePair @JvmOverloads constructor(
    key: String?,
    open val value: Any?,
    open val isEncoded: Boolean = false,
) {
    private val originalKey = key
    open val key: String? get() = originalKey

    override fun equals(other: Any?): Boolean {
        if (other === this) return true
        if (other !is KeyValuePair) return false
        return other.key!!.equals(key)
    }

    override fun hashCode(): Int = originalKey!!.hashCode()
}
