package rxhttp.wrapper.param

enum class Method {
    GET, HEAD, POST, PUT, PATCH, DELETE;

    fun isGet() = name == "GET"
    fun isPost() = name == "POST"
    fun isHead() = name == "HEAD"
    fun isPut() = name == "PUT"
    fun isPatch() = name == "PATCH"
    fun isDelete() = name == "DELETE"
}
