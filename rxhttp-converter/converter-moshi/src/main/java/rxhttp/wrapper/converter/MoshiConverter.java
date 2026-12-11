package rxhttp.wrapper.converter;

import com.squareup.moshi.JsonAdapter;
import com.squareup.moshi.Moshi;

import java.io.IOException;
import java.lang.reflect.Type;

import io.ktor.http.ContentType;
import io.ktor.http.content.OutgoingContent;
import rxhttp.wrapper.utils.BuildUtil;
import java.util.List;
import java.util.Map;

import rxhttp.wrapper.callback.JsonConverter;

/**
 * User: ljx
 * Date: 2020/08/06
 * Time: 15:34
 */
public class MoshiConverter implements JvmConverter, JsonConverter {

    private final Moshi moshi;
    private final boolean lenient;
    private final boolean failOnUnknown;
    private final boolean serializeNulls;
    private final ContentType contentType;

    private MoshiConverter(Moshi moshi, boolean lenient, boolean failOnUnknown, boolean serializeNulls, ContentType contentType) {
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
    public static MoshiConverter create(Moshi moshi, ContentType contentType) {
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

    @Override
    public <T> T convert(String text, Type type) throws IOException {
        String body = text.startsWith("\ufeff") ? text.substring(1) : text;
        return this.<T>adapter(type).fromJson(body);
    }

    @Override
    public OutgoingContent convert(Object value) {
        Type type = value instanceof Map ? Map.class : value instanceof List ? List.class : value.getClass();
        return BuildUtil.create(contentType, adapter(type).toJson(value));
    }

    private <T> JsonAdapter<T> adapter(Type type) {
        JsonAdapter<T> adapter = moshi.adapter(type);
        if (lenient) adapter = adapter.lenient();
        if (failOnUnknown) adapter = adapter.failOnUnknown();
        if (serializeNulls) adapter = adapter.serializeNulls();
        return adapter;
    }
}
