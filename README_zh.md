# RxHttp

[English](README.md) | 中文文档

![](https://img.shields.io/badge/API-23+-blue.svg)
[![](https://img.shields.io/badge/change-更新日志-success.svg)](https://github.com/liujingxing/rxhttp/wiki/%E6%9B%B4%E6%96%B0%E6%97%A5%E5%BF%97)
[![](https://img.shields.io/badge/FAQ-常见问题-success.svg)](https://github.com/liujingxing/rxhttp/wiki/FAQ)
[![](https://img.shields.io/badge/掘金-@刘一刀-blue.svg)](https://juejin.cn/user/272334612601559/posts)
<!--[![](https://img.shields.io/badge/QQ群-378530627-red.svg)](https://jq.qq.com/?_wv=1027&k=E53Hakvv)-->

# 使用RxHttp的知名App

<img src="screen/qishui_music.png" alt="汽水音乐 Logo" width="100" height="100"/> <img src="https://github.com/user-attachments/assets/1d263296-19b8-4e06-a19f-b656b0dcf4dc" width="100" height="100"/>

抖音旗下***汽水音乐***(app v18.1.0 设置/关于汽水音乐/开源软件声明 可查)


***加我微信 ljx-studio 拉你进微信群(备注RxHttp)*** 

# 1、主要优势

  ***1. 30秒即可上手，学习成本极低***

  ***2. 史上最优雅的支持 Kotlin 协程***

  ***3. 史上最优雅的处理多个BaseUrl及动态BaseUrl***

  ***4. 史上最优雅的对错误统一处理，且不打破Lambda表达式***

  ***5. 史上最优雅的文件上传/下载/断点下载/进度监听，已适配Android 10***

  ***6. 通过 Ktor ContentNegotiation 配置请求和响应的序列化方式***

  ***7. 支持Get、Post、Put、Delete等任意请求方式，可自定义请求方式***

  ***8. 随发起请求的协程取消***

  ***9. 通过 Ktor 插件处理加解密，支持公共参数、请求头和网络缓存***

# 2、请求示例

Kotlin 中用 Await 获取一次结果，或在收集 Flow 时发起请求。

```kotlin
import rxhttp.toAwait
import rxhttp.toFlow
import rxhttp.wrapper.param.RxHttp

suspend fun loadUser(): User = RxHttp.get("https://api.example.com/users/1")
    .toAwait<User>()
    .await()

val users = RxHttp.get("https://api.example.com/users")
    .toFlow<List<User>>()
```

取消等待结果、收集 Flow 或读取响应的协程即可取消请求。Android 可将协程绑定到生命周期。同一个 `HttpStatement` 的每次执行相互独立，调用对应协程的 `job.cancel()` 即可取消单次执行。需要一起取消的请求可以在同一个父协程中启动，再取消父协程的 `Job`。

***RxHttp与Retrofit对比***

| 功能说明 | RxHttp | [Retrofit](https://github.com/square/retrofit) |
| --- | :---: | :---: |
| 版本| v3.2.6| v2.9.0 |
| 状态| 维护中| 维护中 |
| 标准RESTful风格| ✅ | ✅ |
| 学习成本| 低 | 高|
| 扩展性| 高| 高|
| 源码大小| 73k | 75k |
| jar包大小| 210k  | 123k |
| Kotlin协程| ✅ | ✅ |
| Flow流| ✅ | ✅ |
| 关闭请求 | 手动✅<br>自动✅<br>批量✅| 手动✅<br>自动✅<br>批量✅ |
| 文件上传/下载/进度监听| ✅ | ❌需再次封装|
| Android 10分区存储| ✅ | ❌需再次封装|
| 公共参数| ✅| ❌需再次封装 |
| 多域名/动态域名| ✅好用 | ✅一般 |
| 日志打印| ✅|  ✅ |
| Json数据格式化输出| ✅| ❌需再次封装 |
| 业务code统一判断| ✅ | ❌需再次封装|
| 请求缓存| ✅ | ❌需再次封装|
| 全局加解密| Ktor 插件 | ❌需再次封装 |
| 部分字段解密 | 业务解析器 | ❌需再次封装 |

**说明**

也许你有会有疑问，RxHttp源码大小仅比retrofit大6k的情况下，jar包大小为何会大一倍多？功能太多导致的代码臃肿？并不是，而是由kotlin导致的，在RxHttp内部，为了支持`Await/Flow`，运用了大量的kotlin内联方法及扩展方法，这些方法在编译为字节码后，都会相对较大，其中[AwaitTransform.kt](https://github.com/liujingxing/rxhttp/blob/master/rxhttp/src/main/java/rxhttp/AwaitTransform.kt)、[CallFactoryToAwait.kt](https://github.com/liujingxing/rxhttp/blob/master/rxhttp/src/main/java/rxhttp/CallFactoryToAwait.kt)、[CallFactoryToFlow.kt](https://github.com/liujingxing/rxhttp/blob/master/rxhttp/src/main/java/rxhttp/CallFactoryToFlow.kt)这3个kotlin文件，编译字节码后，就接近70k


# 3、相关文档

30秒上手教程：[30秒上手新一代Http请求神器RxHttp](https://juejin.im/post/5cfcbbcbe51d455a694f94df)

Flow文档：[RxHttp + Flow 三步搞定任意请求](https://juejin.cn/post/7017604875764629540)

Await文档：[RxHttp ，比Retrofit 更优雅的协程体验](https://juejin.im/post/5e77604fe51d4527066eb81a#heading-2)


wiki详细文档：https://github.com/liujingxing/rxhttp/wiki  (此文档会持续更新)

## [(RxHttp 3.0 更新指南，升级必看)](https://github.com/liujingxing/rxhttp/wiki/RxHttp-3.0-%E6%9B%B4%E6%96%B0%E6%8C%87%E5%8D%97%EF%BC%8C%E5%8D%87%E7%BA%A7%E5%BF%85%E7%9C%8B)
 


# 4、上手准备

新版基于 Ktor 3.6.1。Android 要求 `minSdk` 至少为 23、`compileSdk` 至少为 37，默认使用 Ktor 的 Android 引擎和系统 TLS。JVM 使用 Apache5，iOS 使用 Darwin，覆盖 arm64 真机和 Apple Silicon 模拟器。RxHttp 会引入各平台的默认引擎作为运行时依赖。自行创建 `HttpClient` 时，如果代码直接引用某个引擎，在当前模块声明对应的依赖。

## 4.1、添加依赖

在 Gradle 的依赖仓库中添加 `mavenCentral()`。下文的 `4.0.0` 用于演示坐标，接入时请选择已发布的版本，并统一运行库和编译器的版本。

### Android 或 JVM Kotlin 模块

使用 KSP 2.3.12 或更高版本。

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

### KMP 共享模块

在共享模块应用 KSP，将运行库放在 `commonMain`，让 RxHttp 的共享 API 只生成一次。

```kotlin
val rxHttpVersion = "4.0.0"

kotlin {
    sourceSets {
        commonMain {
            kotlin.srcDir(layout.buildDirectory.dir("generated/ksp/metadata/commonMain/kotlin"))
            dependencies {
                implementation("io.github.liujingxing:rxhttp:$rxHttpVersion")
            }
        }
    }
}

dependencies {
    add("kspCommonMainMetadata", "io.github.liujingxing:rxhttp-compiler:$rxHttpVersion")
}

ksp {
    arg("rxhttp_platform", "common")
}
```

让各平台的 KSP 和 Kotlin 编译任务依赖 `kspCommonMainKotlinMetadata`，以便编译生成的 API。 [含目标平台和任务配置的共享模块示例](integration-tests/shared/build.gradle.kts)

### JVM 代码生成

RxHttp 4 仅通过 KSP 生成请求构建器。混编项目可在 Kotlin 模块中生成代码，再向 Java 调用方提供所需的业务接口。见 [Kotlin/JVM 示例](integration-tests/jvm-consumer) 和 [Maven 运行库配置](maven_dependency.md)。

## 4.2、配置请求

- 用 `RxHttpPlugins.init(HttpClient)` 配置全局客户端，用 `setHttpClient(...)` 或 `@KtorClient` 为部分请求指定客户端。
- 在 Ktor 客户端安装 `rxhttp.wrapper.http.RxHttpLogging` 保留 RxHttp 日志格式，也可以选用 Ktor 自带的 `Logging`。`segmentPrint` 控制 Android 长日志分段，`indentSpaces = -1` 保留原有 JSON 格式。文本消息体只记录有限长度的预览，带内容编码的消息体、二进制消息体和流式上传只记录摘要。
- `@DefaultDomain` 为相对 URL 提供默认域名。Kotlin 中可标注有 backing field 的公开顶层属性。
- 默认生成包名为 `rxhttp.wrapper.param`。多个模块各自生成时，通过 KSP 的 `rxhttp_package` 区分包名。
- Android、JVM 和 iOS 的默认客户端已统一配置 `install(ContentNegotiation) { json() }`。在模型模块启用 Kotlin 序列化编译器插件，给模型添加 `@Serializable`。
- 泛型 `@Parser` 优先使用伴生对象的 `create<T>()` 工厂，也可通过构造方法接收 `KType`。JVM 和 Android 项目使用 Gson 时需自行添加与 Ktor 版本一致的 `io.ktor:ktor-serialization-gson`。
- 从默认客户端派生时无需重复注册。自建客户端要自动转换 JSON 时请安装 `ContentNegotiation` 并注册 `json()`。对象请求默认按 JSON 发送，响应的 `Content-Type` 需要匹配已注册的格式。[配置示例](docs/migration-3.5.2-to-4.0.md#自定义解析器和转换器)

## 4.3、从 3.x 升级

RxHttp 3.x 产物仍由 JitPack 提供。升级到 4.x 时，需要更新依赖坐标并检查受影响的 API。 [3.x 的 JitPack 产物](https://jitpack.io/#liujingxing/rxhttp) · [3.5.2 → 4.0 迁移指南](docs/migration-3.5.2-to-4.0.md) · [OkHttp 与 Ktor 用法对照](docs/okhttp-vs-ktor.md)

| 原有用法 | Ktor 版本 |
| --- | --- |
| `init(OkHttpClient)`、`@OkClient`、拦截器、TLS 配置 | 使用 `init(HttpClient)`、`@KtorClient` 以及 Ktor 插件和引擎配置。需要原生 OkHttp 连接或事件的代码继续使用 3.x。 |
| `buildRequest()` 和 `prepareRequest()` | `buildRequest()` 返回 Ktor 的 `HttpRequestBuilder`，`prepareRequest()` 返回可重复执行的 Ktor `HttpStatement`。 |
| `OkResponse<T>` | 通过 `toAwait<T>().toAwaitRxHttpResponse()` 或 `toFlow<T>().toFlowRxHttpResponse()` 获取 `RxHttpResponse`，其 `raw()` 返回 Ktor 的 `HttpResponse`。 |
| Java 同步请求 | 在 Kotlin 中使用 Await、Flow 或 `prepareRequest().execute { ... }` 执行请求。 |
| OkHttp 请求体、自定义解析器和下载回调 | 通过 `setBody(model)` 交给 Ktor 序列化，原始内容可使用 `OutgoingContent` 和 `PartData`。自定义解析器实现 `suspend fun onParse(response: HttpResponse)`，下载回调也接收 `HttpResponse`。 |
| 旧磁盘数据 | 用 `LegacyCookieImporter.importCookies(directory, origins, destination)` 按应用指定的域名导入已有 Cookie。响应缓存使用新目录。 |
| 独立写超时和 Darwin 连接超时 | 使用请求总时限或当前 Ktor 引擎提供的超时设置。 |
| Android API 23 以下 | 继续使用 RxHttp 3.x。新版 Android 默认引擎支持 HTTP/1.1。 |

用 `prepareRequest { headers.append("X-Source", "feed") }` 配置单个语句。如需缓存，在使用的客户端安装 `RxHttpCache` 并[配置存储](docs/okhttp-vs-ktor.md#日志缓存和-cookie)。

处理原始响应时可使用 Ktor 的 `bodyAsText()`、`bodyAsBytes()` 或 `bodyAsChannel()`。在挂起调用 `prepareRequest().execute { response -> ... }` 的代码块内读取流式响应。`toAwait<HttpResponse>().await()` 会缓冲响应体，返回后仍可读取。

从源码验证消费工程可使用 [本地验收命令](README.md#verify-locally)。维护者可参考 [Maven Central 发布流程](docs/publishing.md)。

# 5、混淆

Android 产物包含 RxHttp 的混淆规则。请按所用序列化库的要求为自己的 DTO 添加保留规则。

# 6、Demo演示

可构建并运行仓库中的 [Android 示例](app)，体验 Await、Flow 和文件传输。

# 7、Donations
如果它对你帮助很大，并且你很想支持库的后续开发和维护，那么你可以扫下方二维码随意打赏我，就当是请我喝杯咖啡或是啤酒，开源不易，感激不尽

![donations.png](https://p1-juejin.byteimg.com/tos-cn-i-k3u1fbpfcp/fa6d3941c2c944e59831640fa0ece60d~tplv-k3u1fbpfcp-watermark.image?)


# Licenses
```
Copyright 2019 liujingxing

Licensed under the Apache License, Version 2.0 (the "License");
you may not use this file except in compliance with the License.
You may obtain a copy of the License at

   http://www.apache.org/licenses/LICENSE-2.0

Unless required by applicable law or agreed to in writing, software
distributed under the License is distributed on an "AS IS" BASIS,
WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
See the License for the specific language governing permissions and
limitations under the License.
```
