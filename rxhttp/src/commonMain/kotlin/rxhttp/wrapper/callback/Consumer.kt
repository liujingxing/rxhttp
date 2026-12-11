package rxhttp.wrapper.callback

fun interface Consumer<T> {
    fun accept(t: T)
}
