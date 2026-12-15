<!--
- Author: liujingxing
- Date: 2026-12-11 18:04:21 (UTC+08:00)
- AI Tool: OpenAI Codex
- AI Model: `GPT-6.3 Astra`
-->

# RxHttp 3.5.2 → 4.0 迁移指南

本文以仓库中的 RxHttp **3.5.2**（`45ac61af`）和当前 **4.0.0-SNAPSHOT** 为基准。常规的链式请求、Await 和 Flow 继续使用原来的方法。升级时优先检查构建配置、RxJava 和同步请求，以及直接接触 OkHttp 类型的代码。

按接口逐项修改时，可参考 [OkHttp 与 Ktor 用法对照](okhttp-vs-ktor.md)，其中包含请求属性、解密插件、网络重试和日志示例。

## 使用差异速查

| 场景 | 3.5.2 | 4.0.0-SNAPSHOT |
| --- | --- | --- |
| 网络引擎与平台 | OkHttp，面向 Android 和 JVM | Ktor 3.6.1。Android 使用 Ktor Android 引擎和系统 TLS，默认 HTTP/1.1。JVM 使用 Apache5，支持 HTTP/2。iOS 使用 Darwin，覆盖 arm64 真机与 Apple Silicon 模拟器 |
| Android 版本 | 旧项目可通过搭配相应版本的 OkHttp 支持较早的系统 | `minSdk` 为 23，当前 AAR 要求 `compileSdk` 至少为 37 |
| 依赖 | JitPack 的 `com.github.liujingxing.rxhttp:rxhttp`，搭配单独声明的 OkHttp 依赖 | Maven Central 的 `io.github.liujingxing:rxhttp`。纯 Maven JVM 使用 `io.github.liujingxing:rxhttp-jvm`。主库按目标平台引入默认 Ktor 引擎 |
| 代码生成 | KSP、KAPT 或 Java `annotationProcessor` | 仅支持 KSP。KMP 共享代码在 `kspCommonMainMetadata` 生成一次 |
| 常规请求 | `RxHttp.get(...)`、`postForm(...)`、`postJson(...)` 和链式参数 | 继续使用相同的工厂方法、查询参数和字符串请求头 API |
| 结果与取消 | Await、Flow、Java 同步请求、可选 RxJava 2/3 | 在 Kotlin 协程中使用 Await、Flow 或 `prepareRequest().execute { ... }`。Java 同步请求、`toObservableXxx`、`toDownloadObservable` 和 `rxhttp_rxjava` 已移除 |
| 客户端 | `init(OkHttpClient)`、`setOkClient(...)`、`@OkClient` | `init(HttpClient)`、`setHttpClient(...)`、`@KtorClient`。拦截器和 TLS 配置迁到 Ktor 插件与引擎 |
| 底层请求与响应 | `okhttp3.Request`、`Call`、`Response` | `buildRequest()` 返回 Ktor `HttpRequestBuilder`，`prepareRequest()` 返回 `HttpStatement`，`RxHttpResponse.raw()` 返回 Ktor `HttpResponse` |
| 解析与数据 | 默认 Gson，扩展使用 OkHttp 响应体和 Java `Type` | Android、JVM 和 iOS 统一使用 kotlinx.serialization，按 `KType` 解析。自定义解析器通过挂起方法消费响应 |
| 文件传输 | OkHttp 请求体和 `OutputStreamFactory` | 普通文件和 Android `Uri` 上传下载用法保留。自定义响应回调、下载工厂和 Multipart 参数需要换类型 |
| 缓存与 Cookie | 基于旧磁盘格式 | RxHttp 的缓存模式、键与有效期保留。响应缓存重建，Cookie 可按域名导入 |
| 请求日志 | `setDebug(debug, segmentPrint, indentSpaces)` | 在客户端 `install(RxHttpLogging)`，保留 Android `RxHttp` 标签、分段和 JSON 缩进。文本消息体预览最多 64 KiB，二进制消息体与流式上传记录摘要 |

## 1. 更换构建配置

Gradle 使用 `mavenCentral()` 获取 4.x 产物。将原来的 `com.github.liujingxing.rxhttp` 改为 `io.github.liujingxing`，并统一运行库和编译器的版本。`4.0.0` 用于演示，接入时请选择已经发布的版本。3.x 产物继续由 JitPack 提供。如果其他依赖仍使用 JitPack，可以保留现有仓库配置。 [3.x 的 JitPack 产物](https://jitpack.io/#liujingxing/rxhttp) · [本地源码验收](../README.md#verify-locally)

### Android 或 JVM Kotlin 工程

原来已使用 KSP 的工程更新运行库和编译器坐标即可。使用 KAPT 的工程，将 RxHttp 的 `kapt(...)` 换为 `ksp(...)`。如果工程里的其他处理器仍依赖 KAPT，可保留它们的配置。

```kotlin
plugins {
    id("com.google.devtools.ksp") version "2.3.12"
}

val rxHttpVersion = "4.0.0"

dependencies {
    implementation("io.github.liujingxing:rxhttp:$rxHttpVersion")
    ksp("io.github.liujingxing:rxhttp-compiler:$rxHttpVersion")
}
```

删除 RxHttp 的 `rxhttp_rxjava` 参数。仅为 RxHttp 使用的 RxJava、RxAndroid、RxLife 和 OkHttp 依赖也可移除。工程中其他代码仍可继续使用自己的依赖。默认生成包仍为 `rxhttp.wrapper.param`，可用 `rxhttp_package` 调整。

### KMP 共享代码和 JVM 接入

- KMP 将 `io.github.liujingxing:rxhttp` 放入 `commonMain`，通过 `kspCommonMainMetadata` 添加同版本的编译器，并设置 `rxhttp_platform=common`。将 `build/generated/ksp/metadata/commonMain/kotlin` 加入 `commonMain`，让相关 KSP 和编译任务依赖 `kspCommonMainKotlinMetadata`。共享 API 只生成一次。 [完整 KMP 配置](../integration-tests/shared/build.gradle.kts)
- 纯 Java 或 Maven 项目需移除 RxHttp 的 `annotationProcessor`、`annotationProcessorPaths` 和 `-Arxhttp_...` 配置。在启用 KSP 的 Kotlin 模块中生成构建器并封装请求，供 Java 调用。仅引入 `rxhttp-jvm` 只会提供运行库。见 [Kotlin/JVM 配置](../integration-tests/jvm-consumer/build.gradle.kts)。

## 2. 替换 RxJava 与同步调用

原有 Await 和 Flow 写法可直接沿用。单次结果可把 `toObservableString().subscribe(...)` 改为 `toAwaitString().await()`。已有 Flow 处理链可以直接使用 `toFlow<T>()`，需要上传或下载进度时使用 `onProgress { ... }` 或 `toFlowProgress()`。在 Android 页面中，可将执行放入 `lifecycleScope` 或 `viewModelScope`，用协程生命周期管理取消。

**3.5.2 的 RxJava 写法**

```kotlin
val disposable = RxHttp.get("/articles")
    .toObservableString()
    .subscribe(::render, ::showError)
```

**4.0 的挂起函数写法**

```kotlin
import rxhttp.toAwaitString
import rxhttp.wrapper.param.RxHttp

suspend fun loadArticles(): String =
    RxHttp.get("/articles").toAwaitString().await()
```

示例中的相对 URL 需要配置 `@DefaultDomain`，或者换成完整 URL。共享代码中的 URL 模板可继续使用 `%s`、`%d` 等常用占位符。iOS 的格式化只支持 Java 格式语法的子集，带宽度和精度的模板需先自行格式化。旧 `dispose()` 对应取消启动该请求的协程 `Job`。`tag(value)` 和所有 `RxHttpPlugins.cancelAll` 重载已移除，需要一起取消的请求可以放在同一个父协程下。原来的类型化 `tag(Class, value)` 改为 `attribute(AttributeKey<T>, value)`。

旧同步请求迁到 Kotlin 协程，定制解析使用挂起 `Parser`。显式 `prepareRequest()`、Await 和 Flow 都随执行它们的协程取消。要取消单次执行，调用对应协程的 `job.cancel()`。

## 3. 配置 Ktor 客户端、超时和日志

默认客户端和引擎由 RxHttp 按平台提供。自行创建客户端的代码如果直接引用某个引擎，在当前模块声明相应的 Ktor 依赖。原来的 `RxHttpPlugins.init(okHttpClient)`、`getOkHttpClient()`、`newOkClientBuilder()` 对应新版的 `init(httpClient)`、`getHttpClient()` 及 Ktor 客户端配置。给现有默认客户端派生配置，可以保留 RxHttp 已装入的 `HttpTimeout` 和 `ContentNegotiation`。默认不安装 `HttpCookies`。

**3.5.2**

```kotlin
RxHttpPlugins.init(okHttpClient).setDebug(true, true, 2)
RxHttp.get(url).setOkClient(okHttpClient)
```

**4.0**

```kotlin
import io.ktor.client.plugins.HttpTimeout
import rxhttp.RxHttpPlugins
import rxhttp.wrapper.http.RxHttpLogging
import rxhttp.wrapper.param.RxHttp

val client = RxHttpPlugins.getHttpClient().config {
    install(RxHttpLogging) {
        segmentPrint = true
        indentSpaces = 2
    }
    install(HttpTimeout) {
        connectTimeoutMillis = 5_000
        socketTimeoutMillis = 10_000
    }
}
RxHttpPlugins.init(client)
RxHttp.get(url).setHttpClient(client).requestTimeout(15_000)
```

RxHttp 将单请求连接超时直接传给 Ktor。iOS Darwin 会忽略该设置，可用 `requestTimeout(ms)` 控制总时限。超时单位仍为毫秒，`connectTimeout(ms)` 是建立连接的时限，`readTimeout(ms)` 映射为 socket 空闲超时。这三个方法传入 `0` 可清除对应的单请求覆盖，负数会抛出 `IllegalArgumentException`。`requestTimeout(ms)` 还限制缓存读取和业务解析的总用时。已移除 `writeTimeout(ms)`，独立写超时需按所用引擎的能力配置。自行创建并注入 `HttpClient` 时，使用 Ktor 的 `HttpTimeout` 插件来应用请求上的连接和读取超时。

`@OkClient(name = "ApiClient")` 改为标注 Ktor `HttpClient` 的 `@KtorClient(name = "ApiClient")`。生成的 `setApiClient()` 仍按注解名称决定。Android 默认使用系统 TLS、证书链和域名校验。 [Ktor 引擎的 TLS 配置](https://ktor.io/docs/client-ssl.html)

旧版由 OkHttp 处理透明 gzip。新版的压缩与解压行为取决于引擎。应用若自行设置 `Accept-Encoding`，请核对客户端是否已配置对应的解压插件。 [Ktor 响应压缩](https://ktor.io/docs/client-content-encoding.html)

日志由每个客户端独立配置。仅在调试环境安装 `RxHttpLogging`，或直接使用 Ktor 的 `Logging`。`segmentPrint` 控制 Android 的长日志分段，`indentSpaces` 指定 JSON 缩进空格数，`-1` 保留接收的 JSON 格式。新版记录请求、响应、耗时和异常，输出包含 URL、请求头、响应头和文本消息体预览，正文预览上限为 64 KiB。`Content-Encoding` 为非 `identity` 值的消息体记录摘要。

## 4. 迁移底层类型、自定义解析器和转换器

### 对外类型对照

| 3.5.2 类型或入口 | 4.0 的 Ktor 类型 |
| --- | --- |
| `okhttp3.OkHttpClient` | `io.ktor.client.HttpClient`，用于全局初始化、单个请求和 `@KtorClient` |
| `okhttp3.Request` / `Request.Builder` | `buildRequest()` 返回 `io.ktor.client.request.HttpRequestBuilder`。执行后的 `response.request` 是 `io.ktor.client.request.HttpRequest`，可用 `response.request.attributes` 读取业务属性 |
| `okhttp3.Response` | `io.ktor.client.statement.HttpResponse`，用于 `execute { ... }`、`RxHttpResponse.raw()`、解析器和下载回调 |
| `okhttp3.Headers` / `Headers.Builder` | `io.ktor.http.Headers` / `HeadersBuilder`。`getHeader(name)` 的返回值为可空字符串 |
| `HttpUrl` / `HttpUrl.Builder`、`MediaType` | `io.ktor.http.Url` / `URLBuilder`、`ContentType`。异常的 `getHttpUrl()` 也返回 Ktor `Url` |
| `RequestBody`、`MultipartBody.Part` | `io.ktor.http.content.OutgoingContent`、`PartData` |
| `setBody(okio.ByteString, MediaType?)` | `setBody(kotlinx.io.bytestring.ByteString, ContentType?)`，按原始字节发送 |
| `Protocol`、`Cookie` | `io.ktor.http.HttpProtocolVersion`、`Cookie`。通过 `response.version` 获取 HTTP 协议版本 |
| `cacheControl(okhttp3.CacheControl)` | 在 `Param` 或生成的链式 API 上传入 `io.ktor.http.CacheControl`，也可传入 Cache-Control 字符串 |

### 没有一一对应的类型或能力

| 3.5.2 类型或行为 | 4.0 的处理方式 |
| --- | --- |
| `OkHttpClient.Builder` | 用 Ktor `HttpClientConfig` 配置客户端，或用 `HttpClient.config { ... }` 派生新客户端。TLS、代理、DNS 和连接池设置取决于所选引擎 |
| `okhttp3.Call` / `Callback`、`enqueue(...)` | `prepareRequest()` 返回可重复执行的 `HttpStatement`。旧回调可迁到 Await、Flow 或 `execute { ... }` |
| `ResponseBody` / `okio.BufferedSource` | 挂起读取用 `bodyAsText()`、`bodyAsBytes()` 或 `bodyAsChannel()`，流式通道是 `io.ktor.utils.io.ByteReadChannel`。在 `execute { ... }` 块内消费流式响应 |
| `CookieJar`、`ICookieJar` | 配置 Ktor `HttpCookies` 和 `CookiesStorage`，或使用 RxHttp 的 `CookieStore`。Cookie 存取可以挂起 |
| `Interceptor.Chain`、`EventListener`、`Dispatcher` | 在 Ktor 插件中迁移请求与响应处理，通过引擎配置管理连接与调度；拦截顺序、逐连接事件和请求队列接口因引擎而异 |
| `Handshake`、连接对象、原生重定向或缓存响应链 | `HttpResponse` 可读取 HTTP 协议、状态、响应头、实际请求和时间。TLS 握手、对端证书和中间连接信息取决于引擎，RxHttp 没有统一的公开接口 |
| 双工请求体和单次写入标记 | 可用 `OutgoingContent` 流式上传。双工行为取决于引擎，单次使用的输入源需要由调用方管理 |
| 旧响应缓存目录 | 需要重建响应缓存。Cookie 按已知来源单独导入，参见[缓存与 Cookie](#5-处理缓存cookie-和文件) |
| 独立写超时、Darwin 单次连接超时 | 可以设置请求总时限，其他超时按引擎能力配置，参见[客户端配置](#3-配置-ktor-客户端超时和日志) |

### 自定义解析器和转换器

| 3.5.2 入口 | 4.0 的写法 |
| --- | --- |
| `Parser<T>.onParse(okhttp3.Response)` | 直接实现 `Parser<T>` 的单个挂起方法 `suspend fun onParse(response: HttpResponse): T`。`toAwait(parser)` 和 `toFlow(parser)` 将流式响应传给该方法，在方法内消费响应体 |
| `@Parser(name, wrappers = [...])` | Kotlin 自定义解析器使用 `@Parser(name)`，由 KSP 生成 `toAwaitXxx<T>()` 和 `toFlowXxx<T>()`。原 `wrappers` 已移除 |
| `IConverter`、`@Converter`、`setConverter` 和独立转换器模块 | 移除旧依赖和注解，改用 Ktor `ContentNegotiation`。通过 `setHttpClient(client)` 或 `@KtorClient` 为不同请求选择客户端 |
| 通过异常 `localizedMessage` 提取状态码或业务码 | 显式读取 `HttpStatusCodeException.statusCode` 或 `ParseException.errorCode`。用 `httpUrl` 读取 Ktor `Url`，用 `url` 读取字符串 |

将 `OkResponse<T>`、`toAwaitOkResponse()` 和 `toFlowOkResponse()` 分别改为 `RxHttpResponse<T>`、`toAwaitRxHttpResponse()` 和 `toFlowRxHttpResponse()`。新版继续提供 `code()`、`isSuccessful()`、`body()` 和 `headers()`，`errorBody()` 返回可空的 `ByteArray`。`RxHttpResponse<T>` 会缓冲需通过 `raw()` 读取的响应体。`toAwait<HttpResponse>()` 也会在返回前缓冲响应体，以便在请求作用域结束后读取。

解析器的泛型参数填写解析出的数据类型。使用内置解析器时，通过 `toAwait<T>().toAwaitRxHttpResponse()` 或 `toFlow<T>().toFlowRxHttpResponse()` 获取完整响应。使用 `@Parser(name = "Response")` 生成的解析方法时，通过 `toAwaitResponse<T>().toAwaitRxHttpResponse()` 或 `toFlowResponse<T>().toFlowRxHttpResponse()` 获取完整响应。[Android 示例](../app/src/main/java/com/example/httpsender/requests/AwaitRequests.kt)

```kotlin
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.statement.bodyAsText
import rxhttp.toAwait
import rxhttp.wrapper.param.RxHttp
import rxhttp.wrapper.parse.Parser

val request: HttpRequestBuilder = RxHttp.get("https://api.example.com/users").buildRequest()

suspend fun readResponse(url: String): String =
    RxHttp.get(url).prepareRequest().execute { response -> response.bodyAsText() }

val trimmedText = Parser<String> { response -> response.bodyAsText().trim() }

suspend fun readTrimmedText(url: String): String =
    RxHttp.get(url).toAwait(trimmedText).await()
```

`prepareRequest()` 直接返回 Ktor 的 `HttpStatement`。每次执行都会独立应用缓存、日志和上传进度。Await 和 Flow 还会在执行前读取续传偏移，并将业务解析纳入请求超时。直接使用 `execute { ... }` 时，如需限制整个回调的耗时，请在外层使用 `withTimeout`。

旧代码中的 `CallFactory`、`CallAwait`、`CallFlow` 分别改为 `RequestFactory`、`RequestAwait`、`RequestFlow`，`newCall()` 改为 `prepareRequest()`。原先经 `RxHttpPlugins` 准备请求的代码改用构造器扩展 `toHttpStatement`。上层的 `toAwait()` 和 `toFlow()` 用法不变。升级时请同步更新运行时和编译器，并重新运行 KSP。

自定义 `RequestFactory` 需要实现 `prepareRequest(block: HttpRequestBuilder.() -> Unit): HttpStatement`。保留了无参调用。请将 `block` 传给请求副本，否则续传和进度配置不会生效。

```kotlin
import rxhttp.wrapper.RequestFactory
import rxhttp.wrapper.http.toHttpStatement

val factory = RequestFactory { block ->
    builder.toHttpStatement(client, block)
}
```

请求方法统一使用 Ktor 的 `HttpMethod`，如 `HttpMethod.Post`。原 `addNonAsciiHeader` 和 `setNonAsciiHeader` 分别改用 `addHeader` 和 `setHeader`。

自定义 `@Param` 在新版继续从 `Param` 或对应的子类扩展。`getHttpUrl()` 返回 Ktor `Url`，`getRequestBody()` 返回 `Any?`，可以是待编码对象、已编码的 `OutgoingContent` 或空值。通过 `getRequestBuilder()` 可在构建请求前设置 Ktor 请求头或属性。原先继承 `AbstractParam` 的类改为继承 `Param`，`buildRequestBody()` 改为 `getRequestBody()`。使用 `RequestFactory` 替代 `BodyParamFactory`，需要访问参数时使用具体的 `RxHttp` 包装类。更新运行时和编译器后重新运行 KSP，原先的 `RxHttpAbstractBodyParam` 层已移除。

各平台的自定义泛型解析器可以实现 `Parser<T>`，也可以继承 `SmartParser<T>(type)` 并调用 `super.onParse(response)` 复用状态检查和正文转换。直接创建解析器时使用 `SmartParser<T>(typeOf<T>())`。构造参数改用 `kotlin.reflect.KType`。移除对 `TypeParser`、`TypeUtil`、`Utils.getWrapType` 和 `ParameterizedTypeImpl` 的依赖。用 `typeOf<List<T>>()` 替换 `javaTypeOf` 和手动拼装反射类型的 `parameterizedBy`，调用点的 `T` 需要是具体类型或内联函数的 `reified` 类型参数。

`@Parser` 只声明生成方法的名称。需要解析外层模型时，在解析器的公开伴生对象中提供无参工厂。以下方法放在 `ResponseParser<T>` 内，构造方法须能从公开内联函数访问。

```kotlin
companion object {
    inline fun <reified T> create(): ResponseParser<T> =
        ResponseParser(typeOf<Response<T>>())
}
```

KSP 优先用 `create<T>()` 生成无业务参数的 Await 和 Flow 入口。工厂须为公开、非挂起的普通成员函数，返回当前解析器，泛型参数与解析器一一对应且顺序一致。没有匹配工厂时，KSP 继续向构造方法传入 `typeOf<T>()`。带额外业务参数的构造方法仍生成重载。

示例把 `Response<T>` 和业务码解析放在 `sample-shared/commonMain`，由 KSP 为各平台生成 `toAwaitResponse<T>()` 和 `toFlowResponse<T>()`。Android 示例从 `com.example.httpsender.shared.generated` 导入这两个扩展。[共享 ResponseParser](../sample-shared/src/commonMain/kotlin/com/example/httpsender/parser/ResponseParser.kt)

核心库不再传递 Gson 依赖，`GsonUtil` 的调用改用项目自己的 Gson 实例。生成的 JSON 重载接收 `kotlinx.serialization.json` 的 `JsonObject` 和 `JsonArray`，已有 Gson 节点也可通过 `addAll(node.toString())` 传入。

自建客户端需要安装对应格式的插件。使用 Gson 时添加 `implementation("io.ktor:ktor-serialization-gson:3.6.1")`，版本与 Ktor 保持一致。下面的 Android/JVM 配置让请求对象和响应对象共用 Gson 的字段命名策略。

```kotlin
import com.google.gson.FieldNamingPolicy
import io.ktor.client.HttpClient
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.serialization.gson.gson
import rxhttp.RxHttpPlugins

val client = HttpClient {
    install(ContentNegotiation) {
        gson { setFieldNamingPolicy(FieldNamingPolicy.LOWER_CASE_WITH_UNDERSCORES) }
    }
}
RxHttpPlugins.init(client)
```

RxHttp 默认客户端已在公共代码中注册 Ktor 的 `json()`，无需额外配置。自建客户端可导入 `io.ktor.serialization.kotlinx.json.json` 并使用 `install(ContentNegotiation) { json() }`。模型所在模块需启用 Kotlin 序列化插件并标注 `@Serializable`，或提供对应的序列化器。

`postBody(url).setBody(model)` 会保留泛型类型并在发送时进行序列化。对象默认使用 `application/json`，其他格式需设置相应的请求头。服务端响应的 `Content-Type` 应与注册格式匹配。若服务端把 JSON 标为 `text/plain`，可在客户端为该媒体类型注册处理方式，或使用业务 `Parser` 读取原文。

`postJson` 和 `postJsonArray` 支持动态添加不同类型的字段。自定义序列化器可能无法处理这样的混合集合。需要对嵌套模型应用自定义序列化规则时，建议用 `postBody(url).setBody(model)` 传入完整模型。

### 构造 Ktor 请求体

迁移旧 `RequestBody` 时，从原始字符串、字节或文件构造 Ktor 的 `OutgoingContent`。普通文本可用 `TextContent`，二进制数据可将 `ByteArray` 或 `kotlinx.io.bytestring.ByteString` 传给 `setBody(...)`。文件上传可用对应平台的 `addFile(...)`。

```kotlin
import io.ktor.http.ContentType
import io.ktor.http.content.TextContent
import rxhttp.toAwaitString
import rxhttp.wrapper.param.RxHttp

suspend fun uploadText(url: String, text: String): String =
    RxHttp.postBody(url)
        .setBody(TextContent(text, ContentType.Text.Plain))
        .toAwaitString()
        .await()
```

## 5. 处理缓存、Cookie 和文件

- **响应缓存**。全局 `setCache(...)`、`setExcludeCacheKeys(...)` 已移除。请在 [RxHttpCache 插件](okhttp-vs-ktor.md#日志缓存和-cookie) 中配置目录、容量、默认模式、有效期及 `excludeCacheKeys(...)`。Android/JVM 的 `File` 通过 `directory = file.absolutePath` 传入。单个请求仍可用 `setCacheMode(...)`、`setCacheKey(...)`、`setCacheValidTime(...)` 覆盖默认值。自定义 Param 如曾重写 `buildCacheKey()`，请改为重写 `cacheKeyFactory(url)`，根据所选客户端的排除字段生成键。有效期单位为毫秒。内置自动键区分 HTTP 方法和正文类型，`BodyParam` 还包含媒体类型和正文摘要。只有 2xx 响应会写入缓存。Multipart 和流式请求若要启用缓存，先通过 `setCacheKey(...)` 指定业务键。新版使用配置目录下的 `rxhttp-v4`，需要重新建立缓存。依赖 `ONLY_CACHE` 的页面，升级后的新缓存为空时仍会收到缓存读取失败。直接管理缓存时，对已安装插件的客户端调用 `client.plugin(RxHttpCache).store`，再在协程中调用 `CacheStore` 的 `size()`、`remove(key)` 或 `removeAll()`。
- **Cookie**。为 Ktor `HttpCookies` 配置新版 `CookieStore`。通过 Android/JVM 的挂起函数 `LegacyCookieImporter.importCookies(oldDirectory, origins, store)` 按已知来源导入旧 Cookie，`oldDirectory` 为旧 `File` 目录，`origins` 可传域名或完整基地址。建议在首次请求前完成导入。旧目录保持可用于回退。 [Android 示例配置](../app/src/main/java/com/example/httpsender/RxHttpManager.kt)
- **文件**。`toDownloadAwait(path, append = true)`、`toDownloadFlow(path, append = true)` 和 Android 的 `Context`、`Uri` 重载继续使用。续传收到与本地偏移匹配的 `206 Partial Content` 时才追加，收到 `200 OK` 会重新写入文件。自定义 `OutputStreamFactory` 实现 `openOutputStream(response: HttpResponse, append: Boolean): DownloadSink<T>`，返回结果和 `kotlinx.io.Sink`，并按 `append` 选择打开方式。

## 升级验收

1. 重新生成代码，确认项目中已无 RxHttp 的 KAPT 或 `annotationProcessor` 配置、`rxhttp_rxjava`、`toObservableXxx` 或直接依赖 OkHttp 的旧签名。
2. 对实际服务验证一条 HTTPS 请求和一条非 2xx 请求，检查业务码、错误体及开启日志时的输出。
3. 有登录态、仅缓存页面或断点下载的项目，验证旧 Cookie 导入、冷缓存及续传收到 `206` 和 `200` 时的行为。
4. KMP 共用 DTO 的项目，在 iOS 模拟器执行泛型解析，并编译 iOS arm64 真机目标。JVM 项目验证 KSP 生成的域名和二进制请求接口。 [共享消费测试](../integration-tests/shared) · [JVM 消费测试](../integration-tests/jvm-consumer)
