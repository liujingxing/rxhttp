package rxhttp.wrapper.annotation

@Target(AnnotationTarget.FIELD)
@Retention(AnnotationRetention.BINARY)
annotation class Converter(val name: String = "", val className: String = "")
