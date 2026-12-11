package rxhttp.wrapper.annotation

/** Selects a Ktor client for a generated request builder. */
@Target(AnnotationTarget.FIELD)
@Retention(AnnotationRetention.BINARY)
annotation class KtorClient(val name: String = "", val className: String = "")
