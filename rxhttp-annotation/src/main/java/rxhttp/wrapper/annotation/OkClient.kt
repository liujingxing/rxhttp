package rxhttp.wrapper.annotation

@Target(AnnotationTarget.FIELD)
@Retention(AnnotationRetention.BINARY)
annotation class OkClient(val name: String = "", val className: String = "")
