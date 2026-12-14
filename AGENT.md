# RxHttp 开发指南

RxHttp 是基于 Ktor 的 Kotlin 多平台 HTTP 客户端库。运行时和编译期生成的代码共同提供调用 API，修改公开接口时要检查 Java 和 Kotlin 两侧的调用方式。

## 项目结构

| 模块 | 职责 |
| --- | --- |
| `rxhttp` | 核心运行时。公共请求、解析和缓存位于 src/commonMain，平台实现分布于 jvmAndAndroidMain、jvmMain、androidMain 和 iosMain。 |
| `rxhttp-annotation` | commonMain 中的 Kotlin 注解，供运行时和编译器共用。 |
| `rxhttp-compiler` | 通过 KSP 生成 Kotlin 代码。处理器入口为 `KspProcessor.kt`。 |
| `app` | Kotlin 和 Jetpack Compose 示例，通过 KSP 使用本地编译器模块。 |
| `sample-shared` | 跨平台业务模型、响应解析器和公共 KSP 调用入口。 |
| `integration-tests` | 独立 Gradle 构建，验证本地 Maven 产物的多平台与 Kotlin/JVM 接入。 |

## 本地环境

- 使用 JDK 17 和仓库自带的 Gradle Wrapper。库和集成验证使用 Android SDK Platform 37.0，示例应用还需要 37.1，可在本地 `local.properties` 中设置 `sdk.dir`。
- 模块清单和仓库配置见 `settings.gradle.kts`，依赖版本集中在 `gradle/libs.versions.toml`。核心库与编译器的 JVM 字节码目标为 1.8。

## 六项强制开发规则

### 1. 保持最小改动

只做实现当前需求和满足其余规则所必需的改动。不得引入额外逻辑，也不得进行无关的重构、重命名、格式调整或其他无意义的修改。

### 2. 为新增文件添加文件头注释

每个新增文件都必须标注创建信息。Java、Kotlin 文件的创建信息注释放在最后一条 `import` 语句下方、首个声明及其注解之前。没有 `import` 时放在 `package` 之后；两者都没有时放在首个声明之前。

如果首个声明是类、接口或对象，创建信息注释的结束行必须紧贴声明，中间不留空行。有注解时紧贴第一条注解。已有类说明时，将说明和创建信息写在同一个文档注释块中，说明在前。

```java
/**
 * - Author: liujingxing
 * - Date: 2026-12-10 11:03:48 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */
class Example {}
```

以上为示例。创建文件时按以下规则填写，后续编辑保留原始创建信息。

- `Author` 使用当前仓库的 Git 提交用户名。通过 `git config --get user.name` 读取，若提交时覆盖了作者身份，以 `git var GIT_AUTHOR_IDENT` 输出中邮箱前的姓名为准。
- `Date` 使用文件实际创建时间，统一为东八区，精确到秒。可在创建时运行 `TZ=Asia/Shanghai date '+%Y-%m-%d %H:%M:%S (UTC+08:00)'` 获取。
- `AI Tool` 和 `AI Model` 填写实际使用的工具名称和模型标识，模型标识用反引号包裹。优先使用用户明确提供的完整型号，保留版本号和变体名称。无法确认具体型号时先核实，不得用模型系列名或示例值代替。

其他支持注释的文件使用对应格式的注释语法，保留上述四个字段及顺序。若文件要求首行放置解释器指令或 XML 声明，注释紧随其后。对不支持注释的格式，不得插入会破坏文件有效性的内容。

### 3. 补齐整个文件的代码注释

每次修改代码文件时，必须检查整个文件，包括本次未改动的部分，补齐缺失的注释并更新与代码不符的注释。

- **所有方法和函数**都必须在声明前添加注释，说明用途，必要时说明参数、返回值、副作用和异常行为。
- **所有条件语句和条件表达式**都必须添加注释，说明判断依据及各分支的处理意图，包括 `if/else`、`when`、`switch`、三元表达式和提前返回的条件。
- **所有复杂逻辑**都必须在对应代码块前或关键步骤处添加注释，说明实现思路、关键约束和边界情况。

注释应简洁、准确，避免逐字复述代码。已有注释符合要求时无需重复添加。

### 4. 同步维护代码文档

所有代码逻辑都必须有对应文档，说明用途、执行流程、分支条件和边界情况。新增、修改或删除逻辑时，同步更新相关文档，优先复用已有文档。

### 5. 为 Compose 页面和组件提供浅色和深色预览

每个 Jetpack Compose 页面和组件都必须同时提供浅色和深色预览。新增或修改页面、组件时，同步补齐或更新两种主题的预览。

### 6. 为所有文件编写对应的测试逻辑

所有单元测试和设备测试统一使用 Kotlin 编写。每个文件都必须有对应的测试逻辑。新增或修改文件时，必须同步补齐或更新测试，覆盖正常流程、适用的边界条件和异常场景，并通过断言验证预期结果。

## RxHttp 项目约定

- 沿用所在文件的语言和格式。不要提交本机配置、缓存或 `build/` 下的生成文件。
- 修改生成的 `RxHttp` API 时，从 `rxhttp-compiler/src/main/java/com/rxhttp/compiler/` 查找对应生成逻辑。涉及注解、泛型或方法签名时，检查 KSP 在公共源码及 JVM 平台的生成结果。
- 运行时版本号由 `generateRxHttpVersion` 从 Gradle 项目版本注入。模板位于 `rxhttp/src/main/java-templates/rxhttp/internal/RxHttpVersion.kt`。
- 公开 API 或接入方式变化时，同步检查 `README.md`、`README_zh.md`、`maven_dependency.md` 和示例调用。

## 验证

从仓库根目录按改动范围选择命令。

| 改动范围 | 命令 |
| --- | --- |
| 核心与注解 | `./gradlew :rxhttp:jvmTest :rxhttp:testAndroidHostTest :rxhttp-annotation:jvmTest` |
| 共享示例 | `./gradlew :sample-shared:jvmTest :sample-shared:testAndroidHostTest :sample-shared:compileKotlinIosArm64 :sample-shared:compileKotlinIosSimulatorArm64` |
| 编译器和应用 | `./gradlew test :app:assembleDebug :app:assembleDebugAndroidTest :app:lintDebug` |

网络测试使用 Ktor `MockEngine`。KSP 由示例、`KspProcessorTest` 和独立消费项目验证。具体流程见[代码逻辑与测试](docs/代码逻辑与测试.md)。本地发布验证使用 `publishAllPublicationsToVerificationRepository`。
