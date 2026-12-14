package rxhttp.wrapper.param;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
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
 * User: ljx
 * Date: 2019-09-09
 * Time: 21:08
 */
public class JsonArrayParam extends AbstractBodyParam<JsonArrayParam> {

    private List<Object> bodyParam;

    /**
     * @param url    request url
     * @param method {@link Method#POST}、{@link Method#PUT}、{@link Method#DELETE}、{@link Method#PATCH}
     */
    public JsonArrayParam(String url, Method method) {
        super(url, method);
    }

    // 获取待发送的请求体。
    @Override
    public RequestBody getRequestBody() {
        final List<?> jsonArray = bodyParam;
        // 未添加数组元素时发送空正文。
        if (jsonArray == null)
            return RequestBody.create(null, new byte[0]);
        return convert(jsonArray);
    }

    /**
     * JsonArray类型请求，所有add系列方法内部最终都会调用此方法
     *
     * @param object Object
     * @return JsonArrayParam
     */
    public JsonArrayParam add(@Nullable Object object) {
        initList();
        bodyParam.add(object);
        return this;
    }

    // 追加当前请求格式支持的参数。
    @Override
    public JsonArrayParam add(String key, @Nullable Object value) {
        HashMap<String, Object> map = new HashMap<>();
        map.put(key, value);
        return add(map);
    }

    // 批量追加请求参数。
    public JsonArrayParam addAll(String jsonElement) {
        JsonElement element = JsonParser.parseString(jsonElement);
        // 将数组元素逐个加入目标。
        if (element.isJsonArray()) {
            return addAll(element.getAsJsonArray());
        // 按键值对追加对象中的字段。
        } else if (element.isJsonObject()) {
            return addAll(element.getAsJsonObject());
        }
        return add(JsonUtil.toAny(element));
    }

    // 批量追加请求参数。
    public JsonArrayParam addAll(JsonObject jsonObject) {
        return addAll(JsonUtil.toMap(jsonObject));
    }

    // 批量追加请求参数。
    @Override
    public JsonArrayParam addAll(@NotNull Map<String, ?> map) {
        initList();
        return super.addAll(map);
    }

    // 批量追加请求参数。
    public JsonArrayParam addAll(JsonArray jsonArray) {
        return addAll(JsonUtil.toList(jsonArray));
    }

    // 批量追加请求参数。
    public JsonArrayParam addAll(List<?> list) {
        initList();
        for (Object object : list) {
            add(object);
        }
        return this;
    }

    // 将JSON片段并入当前请求体。
    public JsonArrayParam addJsonElement(String jsonElement) {
        JsonElement element = JsonParser.parseString(jsonElement);
        return add(JsonUtil.toAny(element));
    }

    // 将JSON片段并入当前请求体。
    public JsonArrayParam addJsonElement(String key, String jsonElement) {
        JsonElement element = JsonParser.parseString(jsonElement);
        return add(key, JsonUtil.toAny(element));
    }

    // 读取请求体中的参数。
    @Nullable
    public List<Object> getBodyParam() {
        return bodyParam;
    }

    // 根据参与缓存的参数生成键。
    @Override
    public String buildCacheKey() {
        List<KeyValuePair> queryPairs = CacheUtil.excludeCacheKey(getQueryParam());
        HttpUrl httpUrl = BuildUtil.getHttpUrl(getSimpleUrl(), queryPairs, getPaths());
        List<Object> list = CacheUtil.excludeCacheKey(bodyParam);
        String json = GsonUtil.toJson(list);
        Builder builder = httpUrl.newBuilder().addQueryParameter("json", json);
        return builder.toString();
    }

    // 按需初始化数组容器。
    private void initList() {
        // 首次添加字段时分配参数集合。
        if (bodyParam == null) bodyParam = new ArrayList<>();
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
        return "JsonArrayParam{" +
            "url = " + url +
            " bodyParam = " + bodyParam +
            '}';
    }
}
