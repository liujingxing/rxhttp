package rxhttp.wrapper.param;


import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import okhttp3.HttpUrl;
import okhttp3.HttpUrl.Builder;
import okhttp3.RequestBody;
import rxhttp.RxHttpPlugins;
import rxhttp.wrapper.callback.IConverter;
import rxhttp.wrapper.callback.JsonConverter;
import rxhttp.wrapper.entity.KeyValuePair;
import rxhttp.wrapper.utils.BuildUtil;
import rxhttp.wrapper.utils.CacheUtil;
import rxhttp.wrapper.utils.GsonUtil;
import rxhttp.wrapper.utils.JsonUtil;

/**
 * post/put/patch/delete request
 * Content-Type: application/json; charset=utf-8
 *
 * User: ljx
 * Date: 2019-09-09
 * Time: 21:08
 */
public class JsonParam extends AbstractBodyParam<JsonParam> {

    private Map<String, Object> bodyParam; //请求参数

    /**
     * @param url    request url
     * @param method {@link Method#POST}、{@link Method#PUT}、{@link Method#DELETE}、{@link Method#PATCH}
     */
    public JsonParam(String url, Method method) {
        super(url, method);
    }

    // 获取待发送的请求体。
    @Override
    public RequestBody getRequestBody() {
        final Map<String, Object> bodyParam = this.bodyParam;
        // 没有参数时使用空正文。
        if (bodyParam == null)
            return RequestBody.create(null, new byte[0]);
        return convert(bodyParam);
    }

    // 追加当前请求格式支持的参数。
    @Override
    public JsonParam add(String key, @Nullable Object value) {
        initMap();
        bodyParam.put(key, value);
        return this;
    }

    // 批量追加请求参数。
    public JsonParam addAll(String jsonObject) {
        return addAll(JsonParser.parseString(jsonObject).getAsJsonObject());
    }

    // 批量追加请求参数。
    public JsonParam addAll(JsonObject jsonObject) {
        return addAll(JsonUtil.toMap(jsonObject));
    }

    // 批量追加请求参数。
    @Override
    public JsonParam addAll(@NotNull Map<String, ?> map) {
        initMap();
        return super.addAll(map);
    }

    // 将JSON片段并入当前请求体。
    public JsonParam addJsonElement(String key, String jsonElement) {
        JsonElement element = JsonParser.parseString(jsonElement);
        return add(key, JsonUtil.toAny(element));
    }

    // 读取请求体中的参数。
    public Map<String, Object> getBodyParam() {
        return bodyParam;
    }

    // 根据参与缓存的参数生成键。
    @Override
    public String buildCacheKey() {
        List<KeyValuePair> queryPairs = CacheUtil.excludeCacheKey(getQueryParam());
        HttpUrl httpUrl = BuildUtil.getHttpUrl(getSimpleUrl(), queryPairs, getPaths());
        Map<?, ?> param = CacheUtil.excludeCacheKey(bodyParam);
        String json = GsonUtil.toJson(param);
        Builder builder = httpUrl.newBuilder().addQueryParameter("json", json);
        return builder.toString();
    }

    // 按需初始化对象字段映射。
    private void initMap() {
        // 首次添加字段时分配参数集合。
        if (bodyParam == null) bodyParam = new LinkedHashMap<>();
    }

    // 获取数据转换器。
    @Override
    protected IConverter getConverter() {
        IConverter converter = super.getConverter();
        // 当前转换器不支持 JSON 时回退到全局转换器。
        if (!(converter instanceof JsonConverter)) {
            converter = RxHttpPlugins.getConverter();
        }
        return converter;
    }

    // 生成供诊断使用的文本表示。
    @Override
    public String toString() {
        String url = getSimpleUrl();
        // 只有绝对地址才能安全地构建带参数的日志地址。
        if (url.startsWith("http")) {
            url = getUrl();
        }
        return "JsonParam{" +
            "url = " + url +
            " bodyParam = " + bodyParam +
            '}';
    }
}
