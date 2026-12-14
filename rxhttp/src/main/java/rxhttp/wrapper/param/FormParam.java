package rxhttp.wrapper.param;

import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;

import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.MultipartBody.Part;
import okhttp3.RequestBody;
import rxhttp.wrapper.entity.KeyValuePair;
import rxhttp.wrapper.utils.BuildUtil;
import rxhttp.wrapper.utils.CacheUtil;

/**
 * post/put/patch/delete request
 *
 * Content-Type: application/x-www-form-urlencoded
 *
 * if have file, Content-Type: multipart/form-data
 *
 * call {@link FormParam#setMultiType(MediaType)}, specify Content-Type
 * User: ljx
 * Date: 2019-09-09
 * Time: 21:08
 */
public class FormParam extends AbstractBodyParam<FormParam> implements IPart<FormParam> {

    private MediaType multiType;

    private List<Part> partList;  //Part List
    private List<KeyValuePair> bodyParam; //Param list

    /**
     * @param url    request url
     * @param method {@link Method#POST}、{@link Method#PUT}、{@link Method#DELETE}、{@link Method#PATCH}
     */
    public FormParam(String url, Method method) {
        super(url, method);
    }

    // 追加当前请求格式支持的参数。
    @Override
    public FormParam add(String key, @Nullable Object value) {
        // 忽略未提供的参数值。
        return value == null ? this : add(new KeyValuePair(key, value));
    }

    // 追加已编码的表单字段。
    public FormParam addEncoded(String key, @Nullable Object value) {
        // 忽略未提供的参数值。
        return value == null ? this : add(new KeyValuePair(key, value, true));
    }

    // 批量追加已编码的表单字段。
    public FormParam addAllEncoded(Map<String, ?> map) {
        for (Entry<String, ?> entry : map.entrySet()) {
            addEncoded(entry.getKey(), entry.getValue());
        }
        return this;
    }

    // 清除匹配的请求体参数。
    public FormParam removeAllBody(String key) {
        remove(bodyParam, key);
        return this;
    }

    // 清除匹配的请求体参数。
    public FormParam removeAllBody() {
        final List<KeyValuePair> bodyParam = this.bodyParam;
        // 已有请求体参数时才进行查找或修改。
        if (bodyParam != null)
            bodyParam.clear();
        return this;
    }

    // 先删除同名字段再写入新值。
    public FormParam set(String key, @Nullable Object value) {
        removeAllBody(key);
        return add(key, value);
    }

    // 替换同名的已编码字段。
    public FormParam setEncoded(String key, @Nullable Object value) {
        removeAllBody(key);
        return addEncoded(key, value);
    }

    // 追加当前请求格式支持的参数。
    private FormParam add(KeyValuePair keyValuePair) {
        List<KeyValuePair> bodyParam = this.bodyParam;
        // 首次添加字段时分配参数集合。
        if (bodyParam == null) {
            bodyParam = this.bodyParam = new ArrayList<>();
        }
        bodyParam.add(keyValuePair);
        return this;
    }

    // 添加分段表单内容。
    @Override
    public FormParam addPart(Part part) {
        // 首次添加分段时分配集合。
        if (partList == null) {
            partList = new ArrayList<>();
            // 未指定分段类型时默认使用 multipart/form-data。
            if (!isMultipart()) setMultiType(MultipartBody.FORM);
        }
        partList.add(part);
        return this;
    }

    //Set the MIME type
    public FormParam setMultiType(MediaType multiType) {
        this.multiType = multiType;
        return this;
    }

    // 判断是否按分段格式提交。
    public boolean isMultipart() {
        return multiType != null;
    }

    // 获取分段请求的媒体类型。
    @Nullable
    public MediaType getMultiType() {
        return multiType;
    }

    // 获取待发送的请求体。
    @Override
    public RequestBody getRequestBody() {
        // 分段表单需要保留各部分媒体类型。
        return isMultipart() ? BuildUtil.buildMultipartBody(multiType, bodyParam, partList)
            : BuildUtil.buildFormBody(bodyParam);
    }

    // 读取已添加的分段内容。
    public List<Part> getPartList() {
        return partList;
    }

    // 读取请求体中的参数。
    public List<KeyValuePair> getBodyParam() {
        return bodyParam;
    }

    // 根据参与缓存的参数生成键。
    @Override
    public String buildCacheKey() {
        List<KeyValuePair> cachePairs = new ArrayList<>();
        List<KeyValuePair> queryPairs = getQueryParam();
        List<KeyValuePair> bodyPairs = bodyParam;
        // 将查询参数纳入请求标识。
        if (queryPairs != null)
            cachePairs.addAll(queryPairs);
        // 将表单参数纳入请求标识。
        if (bodyPairs != null)
            cachePairs.addAll(bodyPairs);
        List<KeyValuePair> pairs = CacheUtil.excludeCacheKey(cachePairs);
        return BuildUtil.getHttpUrl(getSimpleUrl(), pairs, getPaths()).toString();
    }

    // 生成供诊断使用的文本表示。
    @Override
    public String toString() {
        String url = getSimpleUrl();
        // 只有绝对地址才能安全地构建带参数的日志地址。
        if (url.startsWith("http")) {
            url = getUrl();
        }
        return "FormParam{" +
            "url = " + url +
            " bodyParam = " + bodyParam +
            '}';
    }
}
