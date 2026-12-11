# RxHttp 3.5.2 → 4.0 迁移指南

本文以仓库中的 RxHttp **3.5.2**（`45ac61af`）和当前 **4.0.0-SNAPSHOT** 为基准。常规的链式请求、Await 和 Flow 继续使用原来的方法。升级时优先检查构建配置、RxJava 和同步请求，以及直接接触 OkHttp 类型的代码。

## 使用差异速查

| 场景 | 3.5.2 | 4.0.0-SNAPSHOT |
| --- | --- | --- |
| 网络引擎与平台 | OkHttp，面向 Android 和 JVM | Ktor 3.6.1。Android 使用 Ktor Android 引擎和系统 TLS，默认 HTTP/1.1。JVM 使用 Apache5，支持 HTTP/2。iOS 使用 Darwin，覆盖 arm64 真机与 Apple Silicon 模拟器 |
| Android 版本 | 旧项目可通过搭配相应版本的 OkHttp 支持较早的系统 | `minSdk` 为 23，当前 AAR 要求 `compileSdk` 至少为 37 |
| 依赖 | JitPack 的 `com.github.liujingxing.rxhttp:rxhttp`，搭配单独声明的 OkHttp 依赖 | Maven Central 的 `io.github.liujingxing:rxhttp`。纯 Maven JVM 使用 `io.github.liujingxing:rxhttp-jvm`。主库按目标平台引入默认 Ktor 引擎 |
| 代码生成 | KSP、KAPT 或 Java `annotationProcessor` | Kotlin 使用 KSP，Java 模块可使用 `annotationProcessor` 生成请求构建器。KMP 共享代码在 `kspCommonMainMetadata` 生成一次。KAPT 入口已移除 |
| 常规请求 | `RxHttp.get(...)`、`postForm(...)`、`postJson(...)` 和链式参数 | 继续使用相同的工厂方法、查询参数和字符串请求头 API |
| 结果与取消 | Await、Flow、Java 同步请求、可选 RxJava 2/3 | 在 Kotlin 协程中使用 Await、Flow 或 `newCall().useResponse { ... }`。Java 同步请求、`toObservableXxx`、`toDownloadObservable` 和 `rxhttp_rxjava` 已移除 |
| 客户端 | `init(OkHttpClient)`、`setOkClient(...)`、`@OkClient` | `init(HttpClient)`、`setHttpClient(...)`、`@KtorClient`。拦截器和 TLS 配置迁到 Ktor 插件与引擎 |
| 底层请求与响应 | `okhttp3.Request`、`Call`、`Response` | `buildRequest()` 返回 Ktor `HttpRequestBuilder`，`newCall()` 返回 `RxHttpCall`，`OkResponse.raw()` 返回 Ktor `HttpResponse` |
| 解析与数据 | 默认 Gson，扩展使用 OkHttp 响应体和 Java `Type` | Android/JVM 默认仍是 Gson。共享 Kotlin 按 `KType` 解析，iOS 默认使用 kotlinx.serialization。自定义解析器通过挂起方法消费响应 |
| 文件传输 | OkHttp 请求体和 `OutputStreamFactory` | 普通文件和 Android `Uri` 上传下载用法保留。自定义响应回调、下载工厂和 Multipart 参数需要换类型 |
| 缓存与 Cookie | 基于旧磁盘格式 | RxHttp 的缓存模式、键与有效期保留。响应缓存重建，Cookie 可按域名导入 |
| 请求日志 | `setDebug(debug, segmentPrint, indentSpaces)` | 保留开关、Android `RxHttp` 标签、分段和 JSON 缩进。文本消息体预览最多 64 KiB，二进制消息体与流式上传记录摘要 |

## 1. 更换构建配置

Gradle 使用 `mavenCentral()` 获取 4.x 产物。将原来的 `com.github.liujingxing.rxhttp` 改为 `io.github.liujingxing`，并统一运行库、编译器和可选转换器的版本。`4.0.0` 用于演示，接入时请选择已经发布的版本。3.x 产物继续由 JitPack 提供。如果其他依赖仍使用 JitPack，可以保留现有仓库配置。 [3.x 的 JitPack 产物](https://jitpack.io/#liujingxing/rxhttp) · [本地源码验收](../README.md#verify-locally)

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

### KMP 共享代码和纯 Java

- KMP 将 `io.github.liujingxing:rxhttp` 放入 `commonMain`，通过 `kspCommonMainMetadata` 添加同版本的编译器，并设置 `rxhttp_platform=common`。将 `build/generated/ksp/metadata/commonMain/kotlin` 加入 `commonMain`，让相关 KSP 和编译任务依赖 `kspCommonMainKotlinMetadata`。共享 API 只生成一次。 [完整 KMP 配置](../integration-tests/shared/build.gradle.kts)
- Java 模块可通过 `annotationProcessor(...)` 生成请求构建器，再在 Kotlin 协程里执行。纯 Maven JVM 工程将运行库换为 `io.github.liujingxing:rxhttp-jvm`，同组的编译器仍放在 javac 处理器路径。原 Maven 配置若显式指定了 `AnnotationRxJava2Processor` 或 `AnnotationRxJava3Processor`，删除这些处理器项，让 javac 发现新版处理器。 [Maven 配置](../maven_dependency.md)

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

示例中的相对 URL 需要配置 `@DefaultDomain`，或者换成完整 URL。共享代码中的 URL 模板可继续使用 `%s`、`%d` 等常用占位符。iOS 的格式化只支持 Java 格式语法的子集，带宽度和精度的模板需先自行格式化。旧 `dispose()` 对应取消启动该请求的协程 `Job`。请求标签仍可用 `.tag(tag)` 和 `RxHttpPlugins.cancelAll(tag)`。

旧同步请求迁到 Kotlin 协程，定制解析使用挂起 `Parser`。显式 `newCall()`、Await 和 Flow 发出的请求都可用 `RxHttpPlugins.cancelAll(tag)` 或 `RxHttpPlugins.cancelAll(client)` 取消。要取消单次调用，可保留 `newCall()` 返回的 `RxHttpCall` 并调用 `cancel()`。

## 3. 配置 Ktor 客户端、超时和日志

默认客户端和引擎由 RxHttp 按平台提供。自行创建客户端的代码如果直接引用某个引擎，在当前模块声明相应的 Ktor 依赖。原来的 `RxHttpPlugins.init(okHttpClient)`、`getOkHttpClient()`、`newOkClientBuilder()` 对应新版的 `init(httpClient)`、`getHttpClient()` 及 Ktor 客户端配置。给现有默认客户端派生配置，可以保留 RxHttp 已装入的 `HttpTimeout` 和 `HttpCookies`。

**3.5.2**

```kotlin
RxHttpPlugins.init(okHttpClient).setDebug(true, true, 2)
RxHttp.get(url).setOkClient(okHttpClient)
```

**4.0**

```kotlin
import io.ktor.client.plugins.HttpTimeout
import rxhttp.RxHttpPlugins
import rxhttp.wrapper.param.RxHttp

val client = RxHttpPlugins.getHttpClient().config {
    install(HttpTimeout) {
        connectTimeoutMillis = 5_000
        socketTimeoutMillis = 10_000
    }
}
RxHttpPlugins.init(client).setDebug(true, true, 2)
RxHttp.get(url).setHttpClient(client).requestTimeout(15_000)
```

这段超时配置适用于支持连接超时的引擎，例如 Android 和 JVM。iOS Darwin 的单请求连接超时入口会拒绝显式设置，可用 `requestTimeout(ms)` 控制总时限。超时单位仍为毫秒，`connectTimeout(ms)` 是建立连接的时限，`readTimeout(ms)` 映射为 socket 空闲超时。旧 `writeTimeout(ms)` 已弃用，调用会抛出 `UnsupportedOperationException`，独立写超时需按所用引擎的能力配置。自行创建并注入 `HttpClient` 时，使用 Ktor 的 `HttpTimeout` 插件来应用请求上的连接和读取超时。

`@OkClient(name = "ApiClient")` 改为标注 Ktor `HttpClient` 的 `@KtorClient(name = "ApiClient")`。生成的 `setApiClient()` 仍按注解名称决定。Android 默认使用系统 TLS、证书链和域名校验。 [Ktor 引擎的 TLS 配置](https://ktor.io/docs/client-ssl.html)

旧版由 OkHttp 处理透明 gzip。新版的压缩与解压行为取决于引擎。应用若自行设置 `Accept-Encoding`，请核对客户端是否已配置对应的解压插件。 [Ktor 响应压缩](https://ktor.io/docs/client-content-encoding.html)

日志仍用 `setDebug(true, true, 2)`。第二个参数控制 Android 的长日志分段，第三个参数指定 JSON 缩进空格数，`-1` 保留接收的 JSON 格式。新版记录请求、响应、耗时和异常，输出包含 URL、请求头、响应头和文本消息体预览，正文预览上限为 64 KiB。`Content-Encoding` 为非 `identity` 值的消息体记录摘要。

## 4. 迁移底层类型、自定义解析器和转换器

### 对外类型对照

| 3.5.2 类型或入口 | 4.0 的 Ktor 类型 |
| --- | --- |
| `okhttp3.OkHttpClient` | `io.ktor.client.HttpClient`，用于全局初始化、单个请求和 `@KtorClient` |
| `okhttp3.Request` / `Request.Builder` | `buildRequest()` 返回 `io.ktor.client.request.HttpRequestBuilder`。执行后的 `response.request` 是 `io.ktor.client.request.HttpRequest`，可用 `rxhttp.wrapper.http.tag` 扩展读取标签 |
| `okhttp3.Response` | `io.ktor.client.statement.HttpResponse`，用于 `useResponse { ... }`、`OkResponse.raw()`、解析器和下载回调 |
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
| `okhttp3.Call` / `Callback`、`enqueue(...)` | `newCall()` 返回可取消的 `RxHttpCall`。旧回调可迁到 Await、Flow 或 `useResponse { ... }` |
| `ResponseBody` / `okio.BufferedSource` | 挂起读取用 `bodyAsText()`、`bodyAsBytes()` 或 `bodyAsChannel()`，流式通道是 `io.ktor.utils.io.ByteReadChannel`。在 `useResponse { ... }` 块内消费流式响应 |
| `CookieJar`、`ICookieJar` | 配置 Ktor `HttpCookies` 和 `CookiesStorage`，或使用 RxHttp 的 `CookieStore`。Cookie 存取可以挂起 |
| `Interceptor.Chain`、`EventListener`、`Dispatcher` | 在 Ktor 插件中迁移请求与响应处理，通过引擎配置管理连接与调度；拦截顺序、逐连接事件和请求队列接口因引擎而异。RxHttp 提供按 tag 取消 |
| `Handshake`、连接对象、原生重定向或缓存响应链 | `HttpResponse` 可读取 HTTP 协议、状态、响应头、实际请求和时间。TLS 握手、对端证书和中间连接信息取决于引擎，RxHttp 没有统一的公开接口 |
| 双工请求体和单次写入标记 | 可用 `OutgoingContent` 流式上传。双工行为取决于引擎，单次使用的输入源需要由调用方管理 |
| 旧响应缓存目录 | 需要重建响应缓存。Cookie 按已知来源单独导入，参见[缓存与 Cookie](#5-处理缓存cookie-和文件) |
| 独立写超时、Darwin 单次连接超时 | 可以设置请求总时限，其他超时按引擎能力配置，参见[客户端配置](#3-配置-ktor-客户端超时和日志) |

### 自定义解析器和转换器

| 3.5.2 入口 | 4.0 的写法 |
| --- | --- |
| `Parser<T>.onParse(okhttp3.Response)` | 直接实现 `Parser<T>` 的单个挂起方法 `suspend fun onParse(response: HttpResponse): T`。`toAwait(parser)` 和 `toFlow(parser)` 将流式响应传给该方法，在方法内消费响应体 |
| `@Parser(name, wrappers = [...])` | Kotlin 自定义解析器使用 `@Parser(name)`，由 KSP 生成 `toAwaitXxx<T>()` 和 `toFlowXxx<T>()`。原 `wrappers` 已移除 |
| 自定义 `IConverter` 读取 `ResponseBody`，接收 Java `Type`，返回 `RequestBody` | 共享转换器实现 `convert(text: String, type: KType)` 并返回 Ktor `OutgoingContent` 作为请求体。需要兼容 Java `Type` 时实现 Android/JVM 的 `JvmConverter`，二进制响应可用 `BinaryResponseConverter` |
| 通过异常 `localizedMessage` 提取状态码或业务码 | 显式读取 `HttpStatusCodeException.statusCode` 或 `ParseException.errorCode`。用 `httpUrl` 读取 Ktor `Url`，用 `url` 读取字符串 |

依赖 `OkResponse<T>` 的代码仍可使用 `code()`、`isSuccessful()`、`body()` 和 `headers()`，`errorBody()` 返回可空的 `ByteArray`。`OkResponse<T>` 会缓冲需通过 `raw()` 读取的响应体。原先的 `toAwait<okhttp3.Response>()` 可换为 `toAwait<HttpResponse>()`，它也会在返回前缓冲响应体，以便在请求作用域结束后读取。

```kotlin
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.statement.bodyAsText
import rxhttp.toAwait
import rxhttp.wrapper.param.RxHttp
import rxhttp.wrapper.parse.Parser

val request: HttpRequestBuilder = RxHttp.get("https://api.example.com/users").buildRequest()

suspend fun readResponse(url: String): String =
    RxHttp.get(url).newCall().useResponse { response -> response.bodyAsText() }

val trimmedText = Parser<String> { response -> response.bodyAsText().trim() }

suspend fun readTrimmedText(url: String): String =
    RxHttp.get(url).toAwait(trimmedText).await()
```

显式 `newCall()`、Await 和 Flow 都通过 `RxHttpCall` 管理请求生命周期，并应用配置的缓存、日志、标签和进度策略。网络请求由内部的 Ktor `HttpStatement` 执行。

自定义 `CallFactory` 只需实现 `newCall(): RxHttpCall`，可用 `RxHttpPlugins.newCall(builder, client)` 从 Ktor 的 `HttpRequestBuilder` 和 `HttpClient` 创建受管理的调用。

自定义 `@Param` 在新版继续从 `Param` 或对应的子类扩展。`getHttpUrl()` 返回 Ktor `Url`，`getRequestBody()` 返回 `OutgoingContent`。通过 `getRequestBuilder()` 可在构建请求前设置 Ktor 请求头或属性。自定义泛型 `@Parser` 在 Android/JVM 侧可继续使用 Java `Type` 构造参数，`commonMain` 使用 `KType`。

Android/JVM 的 Gson DTO 可沿用。iOS 解析共享 DTO 时，给类型加 `@Serializable` 并为 DTO 所在模块应用 Kotlin 序列化插件，或注册相应序列化器。若要在各平台共享同一套 kotlinx.serialization 规则，可在请求或全局选择 `KotlinxJsonConverter`。现有 `converter-moshi`、`converter-jackson`、`converter-fastjson`、`converter-simplexml`、`converter-protobuf` 和 `converter-serialization` 扩展继续供 Android/JVM 使用，依赖版本与主库对齐。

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

- **响应缓存**。`setCache(...)`、`setCacheMode(...)`、`setCacheKey(...)`、`setCacheValidTime(...)` 和 `setExcludeCacheKeys(...)` 继续使用。Android/JVM 保留 `File` 重载，`commonMain` 传目录字符串。有效期单位为毫秒。新版使用配置目录下的 `rxhttp-v4`，需要重新建立缓存。依赖 `ONLY_CACHE` 的页面，升级后的新缓存为空时仍会收到缓存读取失败。直接管理缓存时，将旧 `getCacheOrThrow()` 改为获取可空的 `RxHttpPlugins.getCache()`，再在协程中调用 `CacheStore` 的 `size()`、`remove(key)` 或 `removeAll()`。
- **Cookie**。为 Ktor `HttpCookies` 配置新版 `CookieStore`。通过 Android/JVM 的挂起函数 `LegacyCookieImporter.importCookies(oldDirectory, origins, store)` 按已知来源导入旧 Cookie，`oldDirectory` 为旧 `File` 目录，`origins` 可传域名或完整基地址。建议在首次请求前完成导入。旧目录保持可用于回退。 [Android 示例配置](../app/src/main/java/com/example/httpsender/RxHttpManager.kt)
- **文件**。`toDownloadAwait(path, append = true)`、`toDownloadFlow(path, append = true)` 和 Android 的 `Context`、`Uri` 重载继续使用。续传收到与本地偏移匹配的 `206 Partial Content` 时才追加，收到 `200 OK` 会重新写入文件。自定义 `OutputStreamFactory` 实现 `openOutputStream(response: HttpResponse, append: Boolean): DownloadSink<T>`，返回结果和 `kotlinx.io.Sink`，并按 `append` 选择打开方式。

## 升级验收

1. 重新生成代码，确认项目中已无 RxHttp 的 KAPT 配置、`rxhttp_rxjava`、`toObservableXxx` 或直接依赖 OkHttp 的旧签名。
2. 对实际服务验证一条 HTTPS 请求和一条非 2xx 请求，检查业务码、错误体及开启日志时的输出。
3. 有登录态、仅缓存页面或断点下载的项目，验证旧 Cookie 导入、冷缓存及续传收到 `206` 和 `200` 时的行为。
4. KMP 共用 DTO 的项目，在 iOS 模拟器实际执行一次泛型解析，并编译 iOS arm64 真机目标。使用 javac 的 Java 模块可验证请求构建器生成和编译。 [共享消费测试](../integration-tests/shared) · [Java 构建器验证](../integration-tests/java-consumer)
