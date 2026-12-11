# Maven JVM setup

Use the JVM artifact and place the compiler on the javac annotation processor path to generate request builders in Java. Execute requests from Kotlin coroutines using Await, Flow, or `newCall().useResponse { ... }`. Use `@DefaultDomain` to set a default domain for relative URLs and use the same version for both artifacts.

```xml
<properties>
    <rxhttp.version>4.0.0-SNAPSHOT</rxhttp.version>
</properties>

<dependencies>
    <dependency>
        <groupId>com.github.liujingxing.rxhttp</groupId>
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
                        <groupId>com.github.liujingxing.rxhttp</groupId>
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
