package rxhttp;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import okhttp3.Call;
import okhttp3.Dispatcher;
import okhttp3.OkHttpClient;
import rxhttp.wrapper.cache.CacheManager;
import rxhttp.wrapper.cache.CacheMode;
import rxhttp.wrapper.cache.CacheStrategy;
import rxhttp.wrapper.cache.InternalCache;
import rxhttp.wrapper.callback.Consumer;
import rxhttp.wrapper.callback.IConverter;
import rxhttp.wrapper.callback.Function;
import rxhttp.wrapper.converter.GsonConverter;
import rxhttp.wrapper.param.Param;
import rxhttp.wrapper.utils.LogUtil;

/**
 * User: ljx
 * Date: 2019-07-14
 * Time: 11:24
 */
public class RxHttpPlugins {

    private static final RxHttpPlugins plugins = new RxHttpPlugins();

    private OkHttpClient okClient;

    private Consumer<? super Param<?>> onParamAssembly;
    private Function<String, String> decoder;
    private IConverter converter = GsonConverter.create();

    private List<String> excludeCacheKeys = Collections.emptyList();

    private InternalCache cache;
    private CacheStrategy cacheStrategy = new CacheStrategy(CacheMode.ONLY_NETWORK);

    // 限制插件配置实例的创建。
    private RxHttpPlugins() {
    }

    // 注册全局HTTP客户端。
    public static RxHttpPlugins init(OkHttpClient okHttpClient) {
        plugins.okClient = okHttpClient;
        return plugins;
    }

    // 判断全局客户端是否已初始化。
    public static boolean isInit() {
        return plugins.okClient != null;
    }

    // 取得调用使用的HTTP客户端。
    public static OkHttpClient getOkHttpClient() {
        // 未配置客户端时延迟创建默认实例。
        if (plugins.okClient == null)
            init(getDefaultOkHttpClient());
        return plugins.okClient;
    }

    // 基于默认配置创建客户端构建器。
    public static OkHttpClient.Builder newOkClientBuilder() {
        return getOkHttpClient().newBuilder();
    }

    // 配置调试日志及展示选项。
    public RxHttpPlugins setDebug(boolean debug) {
        return setDebug(debug, false, -1);
    }

    // 配置调试日志及展示选项。
    public RxHttpPlugins setDebug(boolean debug, boolean segmentPrint) {
        return setDebug(debug, segmentPrint, -1);
    }

    // 配置调试日志及展示选项。
    public RxHttpPlugins setDebug(boolean debug, boolean segmentPrint, int indentSpaces) {
        LogUtil.setDebug(debug, segmentPrint, indentSpaces);
        return this;
    }

    /**
     * 设置统一公共参数回调接口,通过该接口,可添加公共参数/请求头，每次请求前会回调该接口
     * 若部分接口不需要添加公共参数,发请求前，调用 RxHttp#setAssemblyEnabled(boolean) 方法设置false即可
     */
    public RxHttpPlugins setOnParamAssembly(Consumer<? super Param<?>> onParamAssembly) {
        this.onParamAssembly = onParamAssembly;
        return this;
    }

    /**
     * 设置统一数据解码/解密器，每次请求成功后会回调该接口并传入Http请求的结果
     * 通过该接口，可以统一对数据解密，并将解密后的数据返回即可
     * 若部分接口不需要回调该接口，发请求前，调用 RxHttp#setDecoderEnabled(boolean) 方法设置false即可
     */
    public RxHttpPlugins setResultDecoder(Function<String, String> decoder) {
        this.decoder = decoder;
        return this;
    }

    // 设置请求和响应转换器。
    public RxHttpPlugins setConverter(IConverter converter) {
        // 缺少转换器时无法完成类型转换。
        if (converter == null)
            throw new IllegalArgumentException("converter can not be null");
        this.converter = converter;
        return this;
    }

    // 获取数据转换器。
    public static IConverter getConverter() {
        return plugins.converter;
    }

    // 执行全局请求参数装配。
    public static void onParamAssembly(@NotNull Param<?> source) {
        // 请求禁用装配时跳过全局回调。
        if (!source.isAssemblyEnabled()) return;
        Consumer<? super Param<?>> consumer = plugins.onParamAssembly;
        // 已注册时才执行参数装配。
        if (consumer != null) {
            consumer.accept(source);
        }
    }

    // Decoder source
    public static String onResultDecoder(String source) throws IOException {
        Function<String, String> f = plugins.decoder;
        // 已注册时才执行结果解码。
        return f != null ? f.apply(source) : source;
    }

    // 配置磁盘缓存及默认策略。
    public RxHttpPlugins setCache(File directory, long maxSize) {
        return setCache(directory, maxSize, CacheMode.ONLY_NETWORK, Long.MAX_VALUE);
    }

    // 配置磁盘缓存及默认策略。
    public RxHttpPlugins setCache(File directory, long maxSize, long cacheValidTime) {
        return setCache(directory, maxSize, CacheMode.ONLY_NETWORK, cacheValidTime);
    }

    // 配置磁盘缓存及默认策略。
    public RxHttpPlugins setCache(File directory, long maxSize, CacheMode cacheMode) {
        return setCache(directory, maxSize, cacheMode, Long.MAX_VALUE);
    }

    // 配置磁盘缓存及默认策略。
    public RxHttpPlugins setCache(File directory, long maxSize, CacheMode cacheMode, long cacheValidTime) {
        // 缓存容量必须为正。
        if (maxSize <= 0) {
            throw new IllegalArgumentException("maxSize > 0 required but it was " + maxSize);
        }
        CacheManager rxHttpCache = new CacheManager(directory, maxSize);
        cache = rxHttpCache.internalCache;
        cacheStrategy = new CacheStrategy(cacheMode, cacheValidTime);
        return this;
    }

    // 获取请求使用的缓存策略。
    public static CacheStrategy getCacheStrategy() {
        return new CacheStrategy(plugins.cacheStrategy);
    }

    // 获取缓存存取接口。
    public static InternalCache getCache() {
        return plugins.cache;
    }

    /**
     * Call {@link RxHttpPlugins#setCache(File,long)} setCache method to set the cache directory and size before using the cache
     */
    public static InternalCache getCacheOrThrow() {
        final InternalCache cache = plugins.cache;
        // 未初始化缓存时无法执行缓存操作。
        if (cache == null) {
            throw new IllegalArgumentException("Call 'setCache(File,long)' method to set the cache directory and size before using the cache");
        }
        return cache;
    }

    // 设置不参与缓存键的参数名。
    public RxHttpPlugins setExcludeCacheKeys(String... keys) {
        excludeCacheKeys = Arrays.asList(keys);
        return this;
    }

    // 读取缓存键排除列表。
    public static List<String> getExcludeCacheKeys() {
        return plugins.excludeCacheKeys;
    }

    //Cancel all requests
    public static void cancelAll() {
        cancelAll(plugins.okClient);
    }

    //Cancel the request according to tag
    public static void cancelAll(Object tag) {
        cancelAll(plugins.okClient, tag);
    }

    // 取消排队和执行中的匹配请求。
    public static void cancelAll(@Nullable OkHttpClient okClient) {
        // 客户端尚未初始化时没有请求可取消。
        if (okClient == null) return;
        okClient.dispatcher().cancelAll();
    }

    // 取消排队和执行中的匹配请求。
    public static void cancelAll(@Nullable OkHttpClient okClient, @Nullable Object tag) {
        // 缺少标签或客户端时不进行匹配。
        if (tag == null || okClient == null) return;
        Dispatcher dispatcher = okClient.dispatcher();

        for (Call call : dispatcher.queuedCalls()) {
            // 只取消指定标签的请求。
            if (tag.equals(call.request().tag())) {
                call.cancel();
            }
        }

        for (Call call : dispatcher.runningCalls()) {
            // 只取消指定标签的请求。
            if (tag.equals(call.request().tag())) {
                call.cancel();
            }
        }
    }

    //Default OkHttpClient object in RxHttp
    private static OkHttpClient getDefaultOkHttpClient() {
        return new OkHttpClient.Builder().build();
    }
}
