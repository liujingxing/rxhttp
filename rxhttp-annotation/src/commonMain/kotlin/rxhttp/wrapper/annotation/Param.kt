package rxhttp.wrapper.annotation

@Target(AnnotationTarget.CLASS)
@Retention(AnnotationRetention.BINARY)
annotation class Param(val methodName: String)
