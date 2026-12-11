package rxhttp.verification;

import io.ktor.client.request.HttpRequestBuilder;
import io.ktor.http.content.OutgoingContent;
import kotlinx.io.bytestring.ByteString;
import org.junit.Test;
import rxhttp.wrapper.param.RxHttp;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;

public class JavaRequestsTest {
    @Test
    public void buildsRequestsWithGeneratedDomains() {
        HttpRequestBuilder request = JavaRequests.buildDefaultRequest();
        assertEquals("GET", request.getMethod().getValue());
        assertEquals("https://rxhttp.test/items/tea?sort=in%20stock", request.getUrl().buildString());
        assertEquals("application/json", request.getHeaders().get("Accept"));
        assertEquals("https://mirror.rxhttp.test/items/tea", JavaRequests.buildMirrorRequest().getUrl().buildString());
    }

    @Test
    public void buildsByteStringAsBinaryBody() {
        byte[] payload = {0, 1, -1};
        ByteString bytes = new ByteString(payload, 0, payload.length);
        HttpRequestBuilder request = RxHttp.postBody("https://rxhttp.test/bytes").setBody(bytes).buildRequest();
        assertEquals("POST", request.getMethod().getValue());
        assertArrayEquals(payload, ((OutgoingContent.ByteArrayContent) request.getBody()).bytes());
    }
}
