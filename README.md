# RxHttp

English | [中文文档](README_zh.md)

# 使用RxHttp的知名App

<img src="screen/qishui_music.png" alt="汽水音乐 Logo" width="100" height="100"/> <img src="https://github.com/user-attachments/assets/1d263296-19b8-4e06-a19f-b656b0dcf4dc" width="100" height="100"/>

抖音旗下***汽水音乐***(app v18.1.0 设置/关于汽水音乐/开源软件声明 可查)

<!--https://uinotes-img.oss-cn-shanghai.aliyuncs.com/logo/origin-webp/321899153012164010.webp-->


# A type-safe Ktor HTTP client for Android, JVM, and iOS


## Send a request

In Kotlin, use Await for one result or Flow for a request that starts when collected.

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

## 1、Feature

- Supports Kotlin coroutines with Await and Flow

- Support Gson, Xml, ProtoBuf, FastJson and other third-party data parsing tools

- Cancels active requests when the calling coroutine is cancelled

- Support global encryption and decryption, add common parameters and headers, network cache, all support a request set up separately

## 2. Setup

RxHttp uses Ktor 3.6.1. Android requires `minSdk` of at least 23 and `compileSdk` of at least 37 and uses Ktor's Android engine with platform TLS. JVM uses Apache5, and iOS uses Darwin on arm64 devices and Apple Silicon simulators. RxHttp brings in the default engines at runtime. If you build your own `HttpClient` and reference an engine explicitly, declare that engine in your module.

Use `mavenCentral()` in your Gradle dependency repositories. The examples use `4.0.0` to illustrate the coordinates. Choose a published version and use it for the runtime, compiler, and any RxHttp converter modules.

### Android or JVM Kotlin with Gradle

Apply KSP 2.3.12 or newer.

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

### Kotlin Multiplatform with shared requests

Apply KSP to the shared module. Add the runtime to `commonMain` and generate the shared API once.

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

Make the target KSP and Kotlin compilation tasks depend on `kspCommonMainKotlinMetadata` so they compile the generated package. [Shared consumer build with target and task configuration](integration-tests/shared/build.gradle.kts)

### Java request builders

To generate request builders in a Java module, add `annotationProcessor("io.github.liujingxing:rxhttp-compiler:$rxHttpVersion")`. Execute the requests from Kotlin coroutines. Maven JVM projects use `io.github.liujingxing:rxhttp-jvm` and can put the compiler on javac's processor path. [Maven JVM setup](maven_dependency.md)

### Request options

- `RxHttpPlugins.init(HttpClient)` configures the global client. `setHttpClient(...)` and `@KtorClient` configure a client for specific requests.
- Call `setDebug(debug, segmentPrint, indentSpaces)` on `RxHttpPlugins.init(client)` to log requests, responses, and exceptions. `segmentPrint` splits long Android logs, and `indentSpaces = -1` leaves JSON formatting as received. Text bodies have a bounded preview. Encoded bodies, binary bodies, and streamed uploads appear as summaries.
- `@DefaultDomain` supplies the base URL for relative requests. For Kotlin, annotate a public, top-level property with a backing field.
- The generated package defaults to `rxhttp.wrapper.param`. Set the KSP option `rxhttp_package` or the javac option `-Arxhttp_package=...` when several modules generate wrappers.
- Android and JVM use Gson by default. iOS JSON models use `@Serializable` or a registered kotlinx.serialization serializer.
- Android and JVM can select a different converter. For example, add `io.github.liujingxing:converter-moshi` at the RxHttp version and configure `setConverter(MoshiConverter.create())`.

### Upgrading from 3.x

RxHttp 3.x artifacts remain on JitPack. To move to 4.x, update the artifact coordinates and check the API mappings, examples, and verification steps. [JitPack for 3.x](https://jitpack.io/#liujingxing/rxhttp) · [3.5.2 → 4.0 migration guide (Chinese)](docs/migration-3.5.2-to-4.0.md)

| Earlier API | Ktor version |
| --- | --- |
| `init(OkHttpClient)` and `@OkClient` | Use `init(HttpClient)` and `@KtorClient`. Configure interceptors and TLS through Ktor plugins and your engine. APIs that require the original OkHttp connection remain available in 3.x. |
| `buildRequest()`, `newCall()` and `OkResponse.raw()` | `buildRequest()` returns Ktor's `HttpRequestBuilder`. `newCall()` returns a managed `RxHttpCall`. `OkResponse.raw()` returns Ktor's `HttpResponse`. |
| Blocking Java requests | Run requests from Kotlin through Await, Flow, or `newCall().useResponse { ... }`. Java modules can still generate request builders. |
| OkHttp request bodies, custom parsers, converters and download callbacks | Build requests with Ktor `OutgoingContent` and `PartData`. Custom Kotlin parsers implement `suspend fun onParse(response: HttpResponse)`, and download callbacks also receive `HttpResponse`. Request converters return `OutgoingContent`. |
| Existing disk data | Use `LegacyCookieImporter.importCookies(directory, origins, destination)` for the application’s known hosts. Response caches start in a new directory. |
| Independent write timeout and Darwin connect timeout | Use a request deadline or a timeout supported by the selected Ktor engine. |
| Android API below 23 | Use RxHttp 3.x. The default Android engine in the Ktor version supports HTTP/1.1. |

For a raw response, use Ktor's `bodyAsText()`, `bodyAsBytes()`, or `bodyAsChannel()`. Read a stream inside `newCall().useResponse { response -> ... }`. `toAwait<HttpResponse>().await()` buffers the body for reading after the call completes.

### Verify locally

On macOS with Android SDK 37 and Xcode, set `ANDROID_HOME` for the standalone consumer build. Stage artifacts from the source checkout, then test the shared consumer and compile the Java request-builder consumer.

```sh
./gradlew :rxhttp-annotation:publishAllPublicationsToVerificationRepository :rxhttp:publishAllPublicationsToVerificationRepository :rxhttp-compiler:publishReleasePublicationToVerificationRepository
./gradlew -p integration-tests :shared:jvmTest :shared:testAndroidHostTest :shared:compileKotlinIosArm64 :shared:iosSimulatorArm64Test
./gradlew -p integration-tests :java-consumer:compileJava -PrxhttpMavenPom
```

For maintainer instructions, see [Publishing to Maven Central](docs/publishing.md).

## 3. Cancel a request

Cancel the coroutine that awaits, collects, or reads the response. Android applications can tie those coroutines to a lifecycle scope. To cancel a specific call, retain the `RxHttpCall` from `newCall()` and call `cancel()`. `RxHttpPlugins.cancelAll(tag)` cancels tagged requests started through `newCall()`, Await, or Flow.

## 4、ProGuard

The Android artifact includes RxHttp consumer keep rules. Apply the keep rules required by your converter to your own DTOs.

## 5、Donations

If this project helps you a lot and you want to support the project's development and maintenance of this project, feel free to scan the following QR code for donation. Your donation is highly appreciated. Thank you!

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
