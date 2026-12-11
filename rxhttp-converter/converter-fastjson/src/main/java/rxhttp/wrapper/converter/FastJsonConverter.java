package rxhttp.wrapper.converter;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.parser.ParserConfig;
import com.alibaba.fastjson.serializer.SerializeConfig;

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
public class FastJsonConverter implements JvmConverter, JsonConverter {

    private final SerializeConfig serializeConfig;
    private final ParserConfig parserConfig;
    private final ContentType contentType;

    private FastJsonConverter(ParserConfig parserConfig, SerializeConfig serializeConfig, ContentType contentType) {
        this.parserConfig = parserConfig;
        this.serializeConfig = serializeConfig;
        this.contentType = contentType;
    }

    public static FastJsonConverter create() {
        return create(ParserConfig.getGlobalInstance(), SerializeConfig.getGlobalInstance());
    }

    public static FastJsonConverter create(ParserConfig parserConfig) {
        return create(parserConfig, SerializeConfig.getGlobalInstance());
    }

    public static FastJsonConverter create(SerializeConfig serializeConfig) {
        return create(ParserConfig.getGlobalInstance(), serializeConfig);
    }

    public static FastJsonConverter create(ParserConfig parserConfig, SerializeConfig serializeConfig) {
        return create(parserConfig, serializeConfig, JsonConverter.MEDIA_TYPE);
    }

    public static FastJsonConverter create(ParserConfig parserConfig, SerializeConfig serializeConfig, ContentType contentType) {
        if (parserConfig == null) throw new NullPointerException("parserConfig == null");
        if (serializeConfig == null) throw new NullPointerException("serializeConfig == null");
        return new FastJsonConverter(parserConfig, serializeConfig, contentType);
    }

    @Override
    public <T> T convert(String result, Type type) throws IOException {
        return JSON.parseObject(result, type, parserConfig);
    }

    @Override
    public OutgoingContent convert(Object value) throws IOException {
        byte[] bytes = JSON.toJSONBytes(value, serializeConfig);
        return BuildUtil.create(contentType, bytes, 0, bytes.length);
    }
}
