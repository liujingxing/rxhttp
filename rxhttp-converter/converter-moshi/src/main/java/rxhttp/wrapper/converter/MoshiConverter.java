package rxhttp.wrapper.converter;

import com.squareup.moshi.JsonAdapter;
import com.squareup.moshi.JsonDataException;
import com.squareup.moshi.JsonReader;
import com.squareup.moshi.JsonWriter;
import com.squareup.moshi.Moshi;

import org.jetbrains.annotations.NotNull;

import java.io.IOException;
import java.lang.reflect.Type;
import java.util.List;
import java.util.Map;

import okhttp3.MediaType;
import okhttp3.RequestBody;
import okhttp3.ResponseBody;
import okio.Buffer;
import okio.BufferedSource;
import okio.ByteString;
import rxhttp.RxHttpPlugins;
import rxhttp.wrapper.callback.JsonConverter;

/**
 * User: ljx
 * Date: 2020/08/06
 * Time: 15:34
 */
public class MoshiConverter implements JsonConverter {

    private static final ByteString UTF8_BOM = ByteString.decodeHex("EFBBBF");

    private final Moshi moshi;
    private final boolean lenient;
    private final boolean failOnUnknown;
    private final boolean serializeNulls;
    private final MediaType contentType;

    // 保存Moshi及读写策略。
    private MoshiConverter(Moshi moshi, boolean lenient, boolean failOnUnknown, boolean serializeNulls, MediaType contentType) {
        this.moshi = moshi;
        this.lenient = lenient;
        this.failOnUnknown = failOnUnknown;
        this.serializeNulls = serializeNulls;
        this.contentType = contentType;
    }

    /**
     * Create an instance using a default {@link Moshi} instance for conversion.
     *
     * @return MoshiConverter
     */
    public static MoshiConverter create() {
        return create(new Moshi.Builder().build());
    }

    /**
     * Create an instance using {@code moshi} for conversion.
     *
     * @param moshi Moshi
     * @return MoshiConverter
     */
    public static MoshiConverter create(Moshi moshi) {
        return create(moshi, JsonConverter.MEDIA_TYPE);
    }

    /**
     * Create an instance using {@code moshi} for conversion.
     *
     * @param moshi Moshi
     * @return MoshiConverter
     */
    public static MoshiConverter create(Moshi moshi, MediaType contentType) {
        // 创建转换器前检查适配器工厂。
        if (moshi == null) throw new NullPointerException("moshi == null");
        return new MoshiConverter(moshi, false, false, false, contentType);
    }

    /**
     * Return a new factory which uses {@linkplain JsonAdapter#lenient() lenient} adapters.
     *
     * @return MoshiConverter
     */
    public MoshiConverter asLenient() {
        return new MoshiConverter(moshi, true, failOnUnknown, serializeNulls, contentType);
    }

    /**
     * Return a new factory which uses {@link JsonAdapter#failOnUnknown()} adapters.
     *
     * @return MoshiConverter
     */
    public MoshiConverter failOnUnknown() {
        return new MoshiConverter(moshi, lenient, true, serializeNulls, contentType);
    }

    /**
     * Return a new factory which includes null values into the serialized JSON.
     *
     * @return MoshiConverter
     */
    public MoshiConverter withNullSerialization() {
        return new MoshiConverter(moshi, lenient, failOnUnknown, true, contentType);
    }

    // 按目标类型解析响应正文。
    @NotNull
    @SuppressWarnings("unchecked")
    @Override
    public <T> T convert(@NotNull ResponseBody body, @NotNull Type type, boolean needDecodeResult) throws IOException {
        JsonAdapter<T> adapter = moshi.adapter(type);
        // 按配置放宽JSON语法检查。
        if (lenient) {
            adapter = adapter.lenient();
        }
        // 严格模式下拒绝未知字段。
        if (failOnUnknown) {
            adapter = adapter.failOnUnknown();
        }
        // 显式保留空值字段。
        if (serializeNulls) {
            adapter = adapter.serializeNulls();
        }
        try {
            BufferedSource source;
            // 解码或读取字符串时先获取完整文本。
            if (needDecodeResult || type == String.class) {
                String result = body.string();
                // 按请求约定先解码响应。
                if (needDecodeResult) {
                    result = RxHttpPlugins.onResultDecoder(result);
                }
                // 字符串目标直接使用响应文本。
                if (type == String.class) {
                    return (T) result;
                }
                source = new Buffer().writeUtf8(result);
            } else {
                source = body.source();
            }
            // Moshi has no document-level API so the responsibility of BOM skipping falls to whatever
            // is delegating to it. Since it's a UTF-8-only library as well we only honor the UTF-8 BOM.
            // 去除UTF8字节顺序标记。
            if (source.rangeEquals(0, UTF8_BOM)) {
                source.skip(UTF8_BOM.size());
            }
            JsonReader reader = JsonReader.of(source);
            T result = adapter.fromJson(reader);
            // 拒绝首个JSON值之后的多余内容。
            if (reader.peek() != JsonReader.Token.END_DOCUMENT) {
                throw new JsonDataException("JSON document was not fully consumed.");
            }
            // 禁止将空结果作为成功响应。
            if (result == null) {
                throw new IllegalStateException("MoshiConverter Could not deserialize body as " + type);
            }
            return result;
        } finally {
            body.close();
        }
    }

    // 将业务值序列化为请求体。
    @SuppressWarnings({"unchecked", "deprecation"})
    @Override
    public <T> RequestBody convert(T value) throws IOException {
        Class<T> clazz;
        // 映射逐项写入JSON对象。
        if (value instanceof Map) {
            clazz = (Class<T>) Map.class;
        // 列表逐项写入JSON数组。
        } else if (value instanceof List) {
            clazz = (Class<T>) List.class;
        } else {
            clazz = (Class<T>) value.getClass();
        }
        JsonAdapter<T> adapter = moshi.adapter(clazz);
        // 按配置放宽JSON语法检查。
        if (lenient) {
            adapter = adapter.lenient();
        }
        // 严格模式下拒绝未知字段。
        if (failOnUnknown) {
            adapter = adapter.failOnUnknown();
        }
        // 显式保留空值字段。
        if (serializeNulls) {
            adapter = adapter.serializeNulls();
        }
        Buffer buffer = new Buffer();
        JsonWriter writer = JsonWriter.of(buffer);
        adapter.toJson(writer, value);
        return RequestBody.create(contentType, buffer.readByteString());
    }
}