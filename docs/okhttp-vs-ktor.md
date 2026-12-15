<!--
- Author: liujingxing
- Date: 2026-12-14 20:56:35 (UTC+08:00)
- AI Tool: OpenAI Codex
- AI Model: `GPT-6`
-->

# RxHttp 3.5.2 与 4.0 用法对照

旧版指 [3.5.2 的 OkHttp 实现](https://github.com/liujingxing/rxhttp/tree/3.5.2)，新版指本仓库的 4.0.0-SNAPSHOT，基于 Ktor 3.6.1。以下示例使用 Kotlin，`url` 表示完整地址。依赖坐标、KSP 配置和平台要求见[迁移指南](migration-3.5.2-to-4.0.md)。

## 先看哪些调用可以保留

以下代码在两个版本中都可以使用。`toAwaitResponse` 等业务扩展仍由项目自己的 `@Parser` 生成。

```kotlin
val text = RxHttp.get(url)
    .addQuery("page", 1)
    .addHeader("X-Source", "app")
    .toAwait<String>()
    .await()
```

| 场景 | 3.5.2 · OkHttp | 4.0 · Ktor |
| --- | --- | --- |
| 全局客户端 | `RxHttpPlugins.init(okClient)` | `RxHttpPlugins.init(client)` |
| 派生配置 | `getOkHttpClient().newBuilder().build()` | `getHttpClient().config { … }`，派生客户端共享引擎 |
| 单个请求 | `setOkClient(okClient)` | `setHttpClient(client)` |
| 生成专用方法 | `@OkClient(name = "ApiClient")` | `@KtorClient(name = "ApiClient")`，仍生成 `setApiClient()` |
| 方法判断 | `param.method.isPost()` | `param.method == HttpMethod.Post` |
| 自定义请求 | `FormParam(url, Method.POST)` | `FormParam(url, HttpMethod.Post)` |
| 请求体 | `okhttp3.RequestBody` | `OutgoingContent` 或交给客户端编码的模型 |
| JSON 转换 | `setConverter(...)`、`@Converter` | `install(ContentNegotiation) { json() }` |
| 全局解码与单请求开关 | `setResultDecoder { … }`、`setDecoderEnabled(false)` | 客户端插件配合 `attribute(key, value)` |
| 分组取消 | `tag(value)`、`cancelAll(value)` | 同组请求由共同的父 `Job` 管理，取消父任务即可 |
| 类型化本地标记 | `tag(String::class.java, "feed")` | `attribute(Source, "feed")`，按业务含义命名键 |
| 请求构建结果 | `okhttp3.Request` | `io.ktor.client.request.HttpRequestBuilder` |
| 执行 | `okhttp3.Call.execute()`、`enqueue(...)` | `prepareRequest()` 返回 Ktor `HttpStatement`，可用 `body<T>()`、`execute { … }`，也可从 RxHttp 直接使用 Await 或 Flow |
| 完整响应 | `toAwaitOkResponse()`、`toFlowOkResponse()` | `toAwaitRxHttpResponse()`、`toFlowRxHttpResponse()` |
| 下载续传 | `toDownloadAwait(path, append = true)` | 用法不变，仍校验分段响应并支持服务器回退到整文件 |
| 日志 | `RxHttpPlugins.init(okClient).setDebug(...)` | 每个客户端选择 `RxHttpLogging` 或 Ktor `Logging` |
| 持久化 Cookie | `cookieJar(CookieStore(file))` | `install(HttpCookies) { storage = CookieStore(path) }` |

## 执行与取消

OkHttp 的 `Call` 只能执行一次。Ktor 的 `HttpStatement` 可以重复执行，每次都会独立查询缓存或发送请求。重复上传前要确保请求体可以再次读取。

```kotlin
val statement = RxHttp.get(url).prepareRequest()
val first = statement.body<String>()
val second = withTimeout(15_000) {
    statement.execute { response ->
        check(response.status.value in 200..299)
        response.bodyAsText()
    }
}
```

直接使用 `body<T>()` 时由 Ktor 读取正文，非 2xx 响应不会自动转为 RxHttp 的状态异常。需要自动检查状态时用 `toAwait<T>().await()`。取消一次执行用对应协程的 `job.cancel()`。原生 `execute { … }` 中的自定义挂起操作由调用方协程管理，示例用 `withTimeout` 限制整个代码块的耗时。

需要同时取消一组请求时，在同一个父协程内启动它们。以下示例中，`scope` 是页面持有的 `CoroutineScope`。

```kotlin
val group = scope.launch {
    launch { RxHttp.get(firstUrl).toAwait<String>().await() }
    launch { RxHttp.get(secondUrl).prepareRequest().body<String>() }
}
// 用户取消时
group.cancel()
```

### 单次请求配置

```kotlin
val request = RxHttp.get(url)
val statement = request.prepareRequest {
    headers.append("X-Source", "feed")
    onDownload { current, total -> println("$current / $total") }
}
val text = statement.body<String>()
```

`onDownload` 来自 `io.ktor.client.plugins`。配置只作用于当前语句，后续 `request.prepareRequest()` 不继承它。启用缓存时，若在代码块内替换正文，或请求头会改变业务结果，请在构建请求前用 `setCacheKey` 区分结果。

## 初始化和超时

| 内置客户端 | 3.5.2 · OkHttp | 4.0 · Ktor |
| --- | --- | --- |
| Cookie | 默认不保存 | 默认不安装 `HttpCookies`，示例应用按需安装 |
| 连接超时 | 10 秒 | 10 秒，Darwin 不支持独立设置 |
| 读写超时 | 读、写各 10 秒 | socket 空闲超时 10 秒，具体行为由引擎决定。Android 引擎映射为读取超时 |
| 整次请求时限 | 默认不限 | 不额外设置 `requestTimeoutMillis`，平台仍可能有自己的限制 |
| HTTP 错误响应 | 可读取状态和正文 | `expectSuccess = false`，由 RxHttp 解析器检查状态 |
| JSON | RxHttp 的 Gson 转换器 | 三个平台统一调用 `json()`，使用 Ktor 默认的 kotlinx.serialization 配置 |

**3.5.2，Android/JVM**

```kotlin
val okClient = OkHttpClient.Builder()
    .connectTimeout(5, TimeUnit.SECONDS)
    .readTimeout(10, TimeUnit.SECONDS)
    .build()

RxHttpPlugins.init(okClient).setDebug(BuildConfig.DEBUG, true, 2)
RxHttp.get(url).setOkClient(okClient).writeTimeout(15_000)
```

**4.0，Android/JVM**。从默认客户端派生会继承 `HttpTimeout` 和 Kotlin JSON 转换器。应用初始化时创建并复用客户端。

```kotlin
import io.ktor.client.plugins.HttpTimeout
import rxhttp.RxHttpPlugins
import rxhttp.wrapper.http.RxHttpLogging
import rxhttp.wrapper.param.RxHttp

val client = RxHttpPlugins.getHttpClient().config {
    install(HttpTimeout) {
        connectTimeoutMillis = 5_000
        socketTimeoutMillis = 10_000
    }
    if (BuildConfig.DEBUG) {
        install(RxHttpLogging) {
            segmentPrint = true
            indentSpaces = 2
        }
    }
}
RxHttpPlugins.init(client)
RxHttp.get(url).setHttpClient(client).requestTimeout(15_000)
```

- `connectTimeout(ms)` 覆盖连接时限。Darwin 不支持独立的单请求连接超时。
- `readTimeout(ms)` 对应 Ktor 的 `socketTimeoutMillis`，限制数据包之间的空闲时间。独立的 `writeTimeout(ms)` 已移除，按具体引擎配置。
- Await 和 Flow 的 `requestTimeout(15_000)` 覆盖缓存读取、网络请求和业务解析。它和旧版的写超时作用范围不同。
- 三个链式超时方法都按毫秒计。传 `0` 清除该项覆盖，负数会抛出异常。自建客户端需安装 `HttpTimeout`。

## 请求参数、请求头和属性

公共头可在 Ktor 的 `defaultRequest { header("X-Source", "app") }` 中设置。需要加入缓存键的查询参数、动态表单或 JSON 字段继续在 `setOnParamAssembly` 中添加。RxHttp 在 Ktor 发送前计算缓存键，`setAssemblyEnabled(false)` 只跳过 RxHttp 的装配回调。`@Domain`、`@DefaultDomain` 和 `addEncoded` 仍可使用。

`addNonAsciiHeader` 和 `setNonAsciiHeader` 分别改用 `addHeader` 和 `setHeader`，实际可发送的字符还受引擎限制。`param.headersBuilder` 与 `param.getRequestBuilder().headers` 指向同一对象。`setHeadersBuilder(other)` 复制调用时的内容，之后修改 `other` 不影响当前请求。

```kotlin
import io.ktor.client.statement.request
import io.ktor.util.AttributeKey
import rxhttp.wrapper.param.RxHttp

val Source = AttributeKey<String>("ArticleSource")
val statement = RxHttp.get(url)
    .attribute(Source, "feed")
    .prepareRequest()

statement.execute { response ->
    val source = response.request.attributes.getOrNull(Source)
    // 在这里消费响应
}
```

`AttributeKey` 来自 `io.ktor.util`。属性只在本地传递，传 `null` 可以移除。生成的 RxHttp 对象会复用首次构建的请求，请在 `buildRequest()`、`prepareRequest()` 或首次执行之前配置完毕。需要两组属性时分别创建请求即可，共用一个客户端。

## 请求和响应的 JSON 转换

**3.5.2** 可以通过 `RxHttpPlugins.init(okClient).setConverter(...)` 全局设置，或在请求上调用 `setConverter(...)`。**4.0** 移除了 `IConverter`、`@Converter` 和配套模块。Android、JVM 和 iOS 均使用 `install(ContentNegotiation) { json() }`。使用默认客户端无需额外安装，业务模型需要可用的序列化器。Android/JVM 切换到 Gson 时，先添加与 Ktor 版本一致的 `implementation("io.ktor:ktor-serialization-gson:3.6.1")`，再配置自建客户端。

```kotlin
import com.google.gson.FieldNamingPolicy
import io.ktor.client.HttpClient
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.serialization.gson.gson
import rxhttp.toAwait
import rxhttp.wrapper.param.RxHttp

// Android/JVM，自建客户端时显式安装需要的插件
val apiClient = HttpClient {
    install(ContentNegotiation) {
        gson { setFieldNamingPolicy(FieldNamingPolicy.LOWER_CASE_WITH_UNDERSCORES) }
    }
}
val items = RxHttp.postBody(url)
    .setHttpClient(apiClient)
    .setBody(listOf(item))
    .toAwait<List<Item>>()
    .await()
```

对象和泛型集合保留类型信息，发送和接收共用客户端配置。传入预编码的 `OutgoingContent` 时直接发送。响应的 `Content-Type` 需匹配注册的媒体类型。不同格式可在一个客户端注册。同为 JSON 却需要不同设置时，可为这一组接口复用专用客户端。没有安装转换插件的客户端仍可读取原始文本和字节。

**业务解析**。旧版示例使用 `TypeParser<T>` 和 `response.convertTo(Response::class, *types)`。新版[共享解析器](../sample-shared/src/commonMain/kotlin/com/example/httpsender/parser/ResponseParser.kt) 使用 `@Parser(name = "Response")`。KSP 生成的代码调用 `ResponseParser.create<T>()`，由该方法传入 `typeOf<Response<T>>()`，调用方仍写 `toAwaitResponse<PageList<Article>>()`。旧注解里的 `wrappers` 用于 RxJava 便捷方法，现已移除。

## 响应解密和网络重试

3.5.2 可以用 `setResultDecoder { decrypt(it) }` 处理文本，再用 `setDecoderEnabled(false)` 跳过个别接口。4.0 的[解密插件示例](../integration-tests/shared/src/commonMain/kotlin/rxhttp/verification/SharedRequests.kt) 采用主动开启的方式。`Decrypt` 和 `responseDecryption` 是示例项目定义的符号，可复制到业务模块，解密函数由应用提供。

```kotlin
val plugin = responseDecryption { bytes -> decryptToUtf8Json(bytes) }
val client = RxHttpPlugins.getHttpClient().config {
    install(plugin)
}

val items = RxHttp.get(url).setHttpClient(client)
    .attribute(Decrypt, true)
    .toAwait<List<Item>>().await()
```

示例只处理带 `X-Encrypted: true` 的 HTTP 200 小型响应，替换正文并更新媒体类型和长度。文件下载和普通请求不要设置该属性。插件在网络接收阶段运行，后续 RxHttp 日志和磁盘缓存可能接触明文。敏感接口应禁用正文日志、使用 `CacheMode.ONLY_NETWORK`。缓存命中不经过网络接收插件，切换解密策略时要隔离旧缓存键。

需要自动重试时可以把下列配置加入客户端。示例只重试一次 HTTP 503 的 GET 请求，避免自动重放写操作。

```kotlin
install(HttpRequestRetry) {
    retryIf(maxRetries = 1) { request, response ->
        request.method == HttpMethod.Get &&
            response.status == HttpStatusCode.ServiceUnavailable
    }
    retryOnExceptionIf { _, _ -> false }
    delayMillis { 500 }
}
```

`Await.retry` 仍可处理业务解析异常。为同一错误同时启用两层重试会增加实际请求次数。[解密、属性和重试测试](../integration-tests/shared/src/commonTest/kotlin/rxhttp/verification/SharedRequestsTest.kt)

## 日志、缓存和 Cookie

默认客户端不安装业务缓存。需要缓存时，在指定客户端上安装 `RxHttpCache`，不同客户端可以使用独立目录和默认策略。以下示例从默认客户端派生，传入的 `cacheDir` 是目录路径字符串。

```kotlin
import rxhttp.RxHttpPlugins
import rxhttp.wrapper.cache.CacheMode
import rxhttp.wrapper.cache.RxHttpCache

val client = RxHttpPlugins.getHttpClient().config {
    install(RxHttpCache) {
        directory = cacheDir
        maxSize = 10L * 1024 * 1024
        cacheMode = CacheMode.READ_CACHE_FAILED_REQUEST_NETWORK
        cacheValidTime = 60_000
        excludeCacheKeys("time")
    }
}

val text = RxHttp.get(url)
    .setHttpClient(client)
    .setCacheValidTime(30_000)
    .toAwait<String>()
    .await()
```

目录和容量必填。未指定策略时默认 `ONLY_NETWORK`，有效期默认不限。示例请求继承客户端的缓存优先策略，将有效期改为 30 秒。用 `setCacheMode(CacheMode.ONLY_NETWORK)` 可跳过该请求的缓存读写。显式 `setCacheKey` 优先于自动键。只排除不改变响应的字段。通过 `client.plugin(RxHttpCache).store` 管理该客户端的存储。

- **保留 RxHttp 格式**。`install(RxHttpLogging)` 在 Ktor 序列化后读取请求，在 RxHttp 消费响应时记录耗时和正文预览。缓存命中也有日志。默认遮盖 Authorization、Proxy-Authorization、Cookie 和 Set-Cookie，URL 和正文仍可能包含敏感信息。正文预览上限为 64 KiB，流式上传不会为了打印而重放。可通过 `logger` 指定 Ktor `Logger`，默认输出保留 Android 分段能力。
- **普通 Ktor 日志**。使用 `install(Logging) { level = LogLevel.HEADERS }`，按需配置 `sanitizeHeader`。它也覆盖直接通过该客户端发起的 Ktor 请求。两种日志选一种即可。
- **业务缓存**。原有五种 `CacheMode` 保留。内置自动键区分 HTTP 方法和正文类型，`BodyParam` 还包含媒体类型和正文摘要。只有 2xx 响应会写入缓存。对象摘要按平台默认 JSON 规则计算，使用自定义编码、用户隔离或多客户端时请显式 `setCacheKey(...)`。Multipart 和流式正文启用缓存时必须提供键，纯网络模式不会为计算缓存键读取上传流。旧版磁盘缓存需重建。
- **Cookie**。由 Ktor `HttpCookies` 收发，持久化按需使用 RxHttp `CookieStore`。旧版 Cookie 可在 Android/JVM 通过 `LegacyCookieImporter` 按来源导入，见[初始化示例](../app/src/main/java/com/example/httpsender/RxHttpManager.kt)。
