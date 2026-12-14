package rxhttp.wrapper.converter;


import com.google.gson.Gson;
import com.google.gson.TypeAdapter;
import com.google.gson.reflect.TypeToken;
import com.google.gson.stream.JsonWriter;

import org.jetbrains.annotations.NotNull;

import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.lang.reflect.Type;

import kotlin.text.Charsets;
import okhttp3.MediaType;
import okhttp3.RequestBody;
import okhttp3.ResponseBody;
import okio.Buffer;
import rxhttp.RxHttpPlugins;
import rxhttp.wrapper.callback.JsonConverter;
import rxhttp.wrapper.utils.GsonUtil;

/**
 * RxHttp 默认的转换器，通过Gson转换数据
 * User: ljx
 * Date: 2019-11-21
 * Time: 22:19
 */
public class GsonConverter implements JsonConverter {

    private final Gson gson;
    private final MediaType contentType;

    // 保存Gson与媒体类型。
    private GsonConverter(Gson gson, MediaType contentType) {
        this.gson = gson;
        this.contentType = contentType;
    }

    // 使用指定配置创建转换器。
    public static GsonConverter create() {
        return create(GsonUtil.buildGson());
    }

    // 使用指定配置创建转换器。
    public static GsonConverter create(Gson gson) {
        return create(gson, JsonConverter.MEDIA_TYPE);
    }

    // 使用指定配置创建转换器。
    public static GsonConverter create(Gson gson, MediaType contentType) {
        // 转换器需要有效的Gson实例。
        if (gson == null) throw new NullPointerException("gson == null");
        return new GsonConverter(gson, contentType);
    }

    // 按目标类型解析响应正文。
    @NotNull
    @SuppressWarnings("unchecked")
    @Override
    public <T> T convert(@NotNull ResponseBody body, @NotNull Type type, boolean needDecodeResult) throws IOException {
        try {
            T t;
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
                t = gson.fromJson(result, type);
            } else {
                t = gson.fromJson(body.charStream(), type);
            }
            // 空解析结果不能交给调用方。
            if (t == null) {
                throw new IllegalStateException("GsonConverter Could not deserialize body as " + type);
            }
            return t;
        } finally {
            body.close();
        }
    }

    // 将业务值序列化为请求体。
    @SuppressWarnings("unchecked")
    @Override
    public <T> RequestBody convert(T value) throws IOException {
        TypeToken<T> typeToken = (TypeToken<T>) TypeToken.get(value.getClass());
        TypeAdapter<T> adapter = this.gson.getAdapter(typeToken);
        Buffer buffer = new Buffer();
        Writer writer = new OutputStreamWriter(buffer.outputStream(), Charsets.UTF_8);
        JsonWriter jsonWriter = gson.newJsonWriter(writer);
        adapter.write(jsonWriter, value);
        jsonWriter.close();
        return RequestBody.create(contentType, buffer.readByteString());
    }
}
