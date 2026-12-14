package rxhttp.wrapper.param;


import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Objects;

import okhttp3.CacheControl;
import okhttp3.Headers;
import okhttp3.Headers.Builder;
import okhttp3.HttpUrl;
import okhttp3.Request;
import okhttp3.RequestBody;
import rxhttp.RxHttpPlugins;
import rxhttp.wrapper.cache.CacheMode;
import rxhttp.wrapper.cache.CacheStrategy;
import rxhttp.wrapper.callback.IConverter;
import rxhttp.wrapper.entity.KeyValuePair;
import rxhttp.wrapper.utils.BuildUtil;
import rxhttp.wrapper.utils.CacheUtil;

/**
 * User: ljx
 * Date: 2019/1/19
 * Time: 14:35
 */
public abstract class AbstractParam<P extends Param<P>> extends Param<P> {

    private String url;    //链接地址
    private Builder HBuilder; //请求头构造器
    private final Method method;  //请求方法
    private final CacheStrategy cacheStrategy;  //缓存策略
    private List<KeyValuePair> queryParam; //查询参数，拼接在Url后面
    private List<KeyValuePair> paths;      //Replace '{XXX}' in the url
    private final Request.Builder requestBuilder = new Request.Builder(); //请求构造器

    private boolean isAssemblyEnabled = true;//是否添加公共参数

    /**
     * @param url    请求路径
     * @param method Method#GET  Method#HEAD  Method#POST  Method#PUT  Method#DELETE  Method#PATCH
     */
    public AbstractParam(@NotNull String url, Method method) {
        this.url = url;
        this.method = method;
        cacheStrategy = RxHttpPlugins.getCacheStrategy();
    }

    // 设置请求地址。
    public P setUrl(@NotNull String url) {
        this.url = url;
        return self();
    }

    // 添加需要转义的路径变量。
    @Override
    public P addPath(String name, Object value) {
        return addPath(new KeyValuePair(name, value));
    }

    // 添加已编码的路径变量。
    @Override
    public P addEncodedPath(String name, Object value) {
        return addPath(new KeyValuePair(name, value, true));
    }

    // 添加需要转义的路径变量。
    private P addPath(KeyValuePair keyValuePair) {
        // 首次添加路径参数时分配列表。
        if (paths == null) paths = new ArrayList<>();
        paths.add(keyValuePair);
        return self();
    }

    // 追加普通查询参数。
    @Override
    public P addQuery(String key, @Nullable Object value) {
        return addQuery(new KeyValuePair(key, value));
    }

    // 追加已编码的查询参数。
    @Override
    public P addEncodedQuery(String key, @Nullable Object value) {
        return addQuery(new KeyValuePair(key, value, true));
    }

    // 追加普通查询参数。
    private P addQuery(KeyValuePair keyValuePair) {
        // 按需初始化查询参数集合。
        if (queryParam == null) queryParam = new ArrayList<>();
        queryParam.add(keyValuePair);
        return self();
    }

    // 获取查询参数集合。
    @Nullable
    public List<KeyValuePair> getQueryParam() {
        return queryParam;
    }

    // 获取路径变量集合。
    public List<KeyValuePair> getPaths() {
        return paths;
    }

    // 读取请求地址。
    @Override
    public final String getUrl() {
        return getHttpUrl().toString();
    }

    // 获取未拼接额外查询参数的地址。
    @Override
    public final String getSimpleUrl() {
        return url;
    }

    // 构造带查询参数的完整地址。
    @Override
    public HttpUrl getHttpUrl() {
        return BuildUtil.getHttpUrl(url, queryParam, paths);
    }

    // 构造注解对应的访问方法。
    @Override
    public Method getMethod() {
        return method;
    }

    // 获取当前请求头快照。
    @Nullable
    @Override
    public final Headers getHeaders() {
        // 没有自定义请求头时保留空值。
        return HBuilder == null ? null : HBuilder.build();
    }

    // 获取可编辑的请求头构建器。
    @Override
    public final Builder getHeadersBuilder() {
        // 按需创建请求头构建器。
        if (HBuilder == null)
            HBuilder = new Builder();
        return HBuilder;
    }

    // 替换请求头构建器。
    @Override
    public P setHeadersBuilder(Builder builder) {
        HBuilder = builder;
        return self();
    }

    // 配置HTTP缓存指令。
    @Override
    public P cacheControl(CacheControl cacheControl) {
        requestBuilder.cacheControl(cacheControl);
        return self();
    }

    // 设置或读取请求关联的标签。
    @Override
    public <T> P tag(Class<? super T> type, T tag) {
        requestBuilder.tag(type, tag);
        return self();
    }

    // 控制是否参与全局参数装配。
    @Override
    public final P setAssemblyEnabled(boolean enabled) {
        isAssemblyEnabled = enabled;
        return self();
    }

    // 判断是否启用参数装配。
    @Override
    public final boolean isAssemblyEnabled() {
        return isAssemblyEnabled;
    }

    // 获取底层请求构建器。
    public Request.Builder getRequestBuilder() {
        return requestBuilder;
    }

    // 获取请求使用的缓存策略。
    @Override
    public final CacheStrategy getCacheStrategy() {
        // 未指定键时再从请求生成缓存键。
        if (getCacheKey() == null) {
            setCacheKey(buildCacheKey());
        }
        return cacheStrategy;
    }

    // 获取当前请求的缓存键。
    @Override
    public final String getCacheKey() {
        return cacheStrategy.getCacheKey();
    }

    // 指定当前请求的缓存键。
    @Override
    public final P setCacheKey(String cacheKey) {
        cacheStrategy.setCacheKey(cacheKey);
        return self();
    }

    // 根据参与缓存的参数生成键。
    public String buildCacheKey() {
        List<KeyValuePair> queryPairs = CacheUtil.excludeCacheKey(getQueryParam());
        return BuildUtil.getHttpUrl(getSimpleUrl(), queryPairs, paths).toString();
    }

    // 读取缓存有效时长。
    @Override
    public final long getCacheValidTime() {
        return cacheStrategy.getCacheValidTime();
    }

    // 设置缓存有效时长。
    @Override
    public final P setCacheValidTime(long cacheTime) {
        cacheStrategy.setCacheValidTime(cacheTime);
        return self();
    }

    // 获取缓存读写模式。
    @Override
    public final CacheMode getCacheMode() {
        return cacheStrategy.getCacheMode();
    }

    // 设置缓存读写模式。
    @Override
    public final P setCacheMode(CacheMode cacheMode) {
        cacheStrategy.setCacheMode(cacheMode);
        return self();
    }

    // 将当前配置固化为HTTP请求。
    @Override
    public final Request buildRequest() {
        RxHttpPlugins.onParamAssembly(this);
        return BuildUtil.buildRequest(this, requestBuilder);
    }

    // 获取数据转换器。
    protected IConverter getConverter() {
        Request request = getRequestBuilder().build();
        IConverter converter = request.tag(IConverter.class);
        return Objects.requireNonNull(converter, "converter can not be null");
    }

    // 使用请求指定的转换器生成正文。
    protected final RequestBody convert(Object object) {
        try {
            return getConverter().convert(object);
        } catch (IOException e) {
            throw new IllegalArgumentException("Unable to convert " + object + " to RequestBody", e);
        }
    }

    // 清除匹配的查询参数。
    @Override
    public P removeAllQuery(String key) {
        remove(queryParam, key);
        return self();
    }

    // 移除指定键的所有参数。
    void remove(List<KeyValuePair> list, String key) {
        // 空列表无需遍历。
        if (list == null) return;
        Iterator<KeyValuePair> iterator = list.iterator();
        while (iterator.hasNext()) {
            KeyValuePair next = iterator.next();
            // 只移除匹配键的参数。
            if (next.getKey().equals(key))
                iterator.remove();
        }
    }

    // 保留链式调用的具体参数类型。
    @SuppressWarnings("unchecked")
    protected P self() {
        return (P) this;
    }
}
