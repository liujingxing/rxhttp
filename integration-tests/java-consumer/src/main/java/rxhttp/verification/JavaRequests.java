package rxhttp.verification;

import io.ktor.client.request.HttpRequestBuilder;
import rxhttp.wrapper.annotation.DefaultDomain;
import rxhttp.wrapper.annotation.Domain;
import rxhttp.wrapper.param.RxHttp;

public class JavaRequests {
    @DefaultDomain
    public static final String BASE_URL = "https://rxhttp.test/";

    @Domain(name = "Mirror")
    public static final String MIRROR_URL = "https://mirror.rxhttp.test/";

    public static HttpRequestBuilder buildDefaultRequest() {
        return RxHttp.get("items/%s", "tea")
            .addQuery("sort", "in stock")
            .addHeader("Accept", "application/json")
            .buildRequest();
    }

    public static HttpRequestBuilder buildMirrorRequest() {
        return RxHttp.get("items/tea").setDomainToMirrorIfAbsent().buildRequest();
    }
}
