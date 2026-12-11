# Maven JVM setup

Use `io.github.liujingxing:rxhttp-jvm` from Maven Central. Apache5 is included as the default Ktor engine. The example uses `4.0.0` to illustrate the coordinates. Choose a published version and use it for both the runtime and the compiler.

Add the compiler to javac's annotation processor path if you generate request builders in Java. Execute requests from Kotlin coroutines using Await, Flow, or `newCall().useResponse { ... }`. Use `@DefaultDomain` to set the base URL for relative requests.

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

<build>
    <plugins>
        <plugin>
            <groupId>org.apache.maven.plugins</groupId>
            <artifactId>maven-compiler-plugin</artifactId>
            <version>3.13.0</version>
            <configuration>
                <release>8</release>
                <annotationProcessorPaths>
                    <path>
                        <groupId>io.github.liujingxing</groupId>
                        <artifactId>rxhttp-compiler</artifactId>
                        <version>${rxhttp.version}</version>
                    </path>
                </annotationProcessorPaths>
                <compilerArgs>
                    <arg>-Arxhttp_android_platform=false</arg>
                </compilerArgs>
            </configuration>
        </plugin>
    </plugins>
</build>
```
