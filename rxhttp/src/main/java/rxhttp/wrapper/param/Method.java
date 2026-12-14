package rxhttp.wrapper.param;

/**
 * 请求方法
 * User: ljx
 * Date: 2019-09-10
 * Time: 23:18
 */
public enum Method {

    GET,
    HEAD,
    POST,
    PUT,
    PATCH,
    DELETE,
    ;

    // 判断请求方法是否为GET。
    public boolean isGet() {
        return name().equals("GET");
    }

    // 判断请求方法是否为POST。
    public boolean isPost() {
        return name().equals("POST");
    }

    // 判断请求方法是否为HEAD。
    public boolean isHead() {
        return name().equals("HEAD");
    }

    // 判断请求方法是否为PUT。
    public boolean isPut() {
        return name().equals("PUT");
    }

    // 判断请求方法是否为PATCH。
    public boolean isPatch() {
        return name().equals("PATCH");
    }

    // 判断请求方法是否为DELETE。
    public boolean isDelete() {
        return name().equals("DELETE");
    }
}
