# Maven JVM runtime

Use `io.github.liujingxing:rxhttp-jvm` from Maven Central. Apache5 is included as the default Ktor engine. Replace `4.0.0` with your published version.

Generic parsers can expose a companion `create<T>()` factory or accept Kotlin `KType` in the constructor. To use Gson, add `io.ktor:ktor-serialization-gson-jvm` matching the Ktor version and register `gson()` in the client’s `ContentNegotiation` configuration.

The dependency below supplies the runtime. RxHttp 4 generates request builders only through KSP. Generate them in a [Kotlin/JVM module](integration-tests/jvm-consumer/build.gradle.kts) and consume that module from Maven.

```xml
<properties>
    <rxhttp.version>4.0.0</rxhttp.version>
</properties>

<dependencies>
    <dependency>
        <groupId>io.github.liujingxing</groupId>
        <artifactId>rxhttp-jvm</artifactId>
        <version>${rxhttp.version}</version>
    </dependency>
</dependencies>
```
