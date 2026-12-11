package rxhttp.wrapper.converter;

import com.fasterxml.jackson.databind.JavaType;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.lang.reflect.Type;

import io.ktor.http.ContentType;
import io.ktor.http.content.OutgoingContent;
import rxhttp.wrapper.utils.BuildUtil;

import rxhttp.wrapper.callback.JsonConverter;

/**
 * User: ljx
 * Date: 2019-11-24
 * Time: 15:34
 */
public class JacksonConverter implements JvmConverter, JsonConverter {

    private final ObjectMapper mapper;
    private final ContentType contentType;

    private JacksonConverter(ObjectMapper mapper, ContentType contentType) {
        this.mapper = mapper;
        this.contentType = contentType;
    }

    public static JacksonConverter create() {
        return create(new ObjectMapper());
    }

    public static JacksonConverter create(ObjectMapper mapper) {
        return create(mapper, JsonConverter.MEDIA_TYPE);
    }

    public static JacksonConverter create(ObjectMapper mapper, ContentType contentType) {
        if (mapper == null) throw new NullPointerException("mapper == null");
        return new JacksonConverter(mapper, contentType);
    }

    @Override
    public <T> T convert(String result, Type type) throws IOException {
        JavaType javaType = mapper.getTypeFactory().constructType(type);
        return mapper.readerFor(javaType).readValue(result);
    }

    @Override
    public OutgoingContent convert(Object value) throws IOException {
        byte[] bytes = mapper.writeValueAsBytes(value);
        return BuildUtil.create(contentType, bytes, 0, bytes.length);
    }
}
