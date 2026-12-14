package rxhttp.wrapper.converter;

import com.fasterxml.jackson.databind.JavaType;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.ObjectReader;
import com.fasterxml.jackson.databind.ObjectWriter;

import org.jetbrains.annotations.NotNull;

import java.io.IOException;
import java.lang.reflect.Type;

import okhttp3.MediaType;
import okhttp3.RequestBody;
import okhttp3.ResponseBody;
import rxhttp.RxHttpPlugins;
import rxhttp.wrapper.callback.JsonConverter;

/**
 * User: ljx
 * Date: 2019-11-24
 * Time: 15:34
 */
public class JacksonConverter implements JsonConverter {

    private final ObjectMapper mapper;
    private final MediaType contentType;

    // 保存Jackson对象映射器。
    private JacksonConverter(ObjectMapper mapper, MediaType contentType) {
        this.mapper = mapper;
        this.contentType = contentType;
    }

    // 使用指定配置创建转换器。
    public static JacksonConverter create() {
        return create(new ObjectMapper());
    }

    // 使用指定配置创建转换器。
    public static JacksonConverter create(ObjectMapper mapper) {
        return create(mapper, JsonConverter.MEDIA_TYPE);
    }

    // 使用指定配置创建转换器。
    public static JacksonConverter create(ObjectMapper mapper, MediaType contentType) {
        // 创建转换器前检查映射器。
        if (mapper == null) throw new NullPointerException("mapper == null");
        return new JacksonConverter(mapper, contentType);
    }

    // 按目标类型解析响应正文。
    @NotNull
    @SuppressWarnings("unchecked")
    @Override
    public <T> T convert(@NotNull ResponseBody body, @NotNull Type type, boolean needDecodeResult) throws IOException {
        try {
            JavaType javaType = mapper.getTypeFactory().constructType(type);
            ObjectReader reader = mapper.readerFor(javaType);
            String result = body.string();
            // 按请求约定先解码响应。
            if (needDecodeResult) {
                result = RxHttpPlugins.onResultDecoder(result);
            }
            // 字符串目标直接使用响应文本。
            if (type == String.class) {
                return (T) result;
            }
            T t = reader.readValue(result);
            // 空解析结果不能交给调用方。
            if (t == null) {
                throw new IllegalStateException("JacksonConverter Could not deserialize body as " + type);
            }
            return t;
        } finally {
            body.close();
        }
    }

    // 将业务值序列化为请求体。
    @SuppressWarnings("deprecation")
    @Override
    public <T> RequestBody convert(T value) throws IOException {
        JavaType javaType = mapper.getTypeFactory().constructType(value.getClass());
        ObjectWriter writer = mapper.writerFor(javaType);
        byte[] bytes = writer.writeValueAsBytes(value);
        return RequestBody.create(contentType, bytes);
    }
}
