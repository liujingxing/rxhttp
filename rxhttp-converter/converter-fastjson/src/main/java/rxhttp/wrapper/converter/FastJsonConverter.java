package rxhttp.wrapper.converter;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.parser.ParserConfig;
import com.alibaba.fastjson.serializer.SerializeConfig;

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
public class FastJsonConverter implements JsonConverter {

    private final SerializeConfig serializeConfig;
    private final ParserConfig parserConfig;
    private final MediaType contentType;

    // 保存FastJson解析和序列化配置。
    private FastJsonConverter(ParserConfig parserConfig, SerializeConfig serializeConfig, MediaType contentType) {
        this.parserConfig = parserConfig;
        this.serializeConfig = serializeConfig;
        this.contentType = contentType;
    }

    // 使用指定配置创建转换器。
    public static FastJsonConverter create() {
        return create(ParserConfig.getGlobalInstance(), SerializeConfig.getGlobalInstance());
    }

    // 使用指定配置创建转换器。
    public static FastJsonConverter create(ParserConfig parserConfig) {
        return create(parserConfig, SerializeConfig.getGlobalInstance());
    }

    // 使用指定配置创建转换器。
    public static FastJsonConverter create(SerializeConfig serializeConfig) {
        return create(ParserConfig.getGlobalInstance(), serializeConfig);
    }

    // 使用指定配置创建转换器。
    public static FastJsonConverter create(ParserConfig parserConfig, SerializeConfig serializeConfig) {
        return create(parserConfig, serializeConfig, JsonConverter.MEDIA_TYPE);
    }

    // 使用指定配置创建转换器。
    public static FastJsonConverter create(ParserConfig parserConfig, SerializeConfig serializeConfig, MediaType contentType) {
        // 解析配置不能为空。
        if (parserConfig == null) throw new NullPointerException("parserConfig == null");
        // 序列化配置不能为空。
        if (serializeConfig == null) throw new NullPointerException("serializeConfig == null");
        return new FastJsonConverter(parserConfig, serializeConfig, contentType);
    }

    // 按目标类型解析响应正文。
    @NotNull
    @SuppressWarnings("unchecked")
    @Override
    public <T> T convert(@NotNull ResponseBody body, @NotNull Type type, boolean needDecodeResult) throws IOException {
        try {
            String result = body.string();
            // 按请求约定先解码响应。
            if (needDecodeResult) {
                result = RxHttpPlugins.onResultDecoder(result);
            }
            // 字符串目标直接使用响应文本。
            if (type == String.class) {
                return (T) result;
            }
            T t = JSON.parseObject(result, type, parserConfig);
            // 空解析结果不能交给调用方。
            if (t == null) {
                throw new IllegalStateException("FastJsonConverter Could not deserialize body as " + type);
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
        return RequestBody.create(contentType, JSON.toJSONBytes(value, serializeConfig));
    }
}
