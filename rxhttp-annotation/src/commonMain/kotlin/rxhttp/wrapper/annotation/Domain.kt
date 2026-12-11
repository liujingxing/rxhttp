package rxhttp.wrapper.annotation

@Target(AnnotationTarget.FIELD)
@Retention(AnnotationRetention.BINARY)
annotation class Domain(val name: String = "", val className: String = "")

@Target(AnnotationTarget.FIELD)
@Retention(AnnotationRetention.BINARY)
annotation class DefaultDomain
