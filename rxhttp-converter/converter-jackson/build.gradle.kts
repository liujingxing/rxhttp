import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    `java-library`
    alias(libs.plugins.kotlin.jvm)
}

dependencies {
    implementation(fileTree("libs") { include("*.jar") })
    compileOnly(projects.rxhttp)
    compileOnly(libs.okhttp)
    api(libs.jackson.core)
    api(libs.jackson.databind)
    api(libs.jackson.annotations)

    // 仅测试使用 Kotlin，避免将标准库加入发布依赖。
    compileOnly(kotlin("stdlib"))
    testImplementation(libs.junit)
}

// 测试需要 RxHttp 和 OkHttp，发布时仍由使用方提供。
configurations.testImplementation {
    extendsFrom(configurations.compileOnly.get())
}

val jdkVersion = providers.gradleProperty("jdk_version").get()

java {
    sourceCompatibility = JavaVersion.toVersion(jdkVersion)
    targetCompatibility = JavaVersion.toVersion(jdkVersion)
}

kotlin.compilerOptions {
    jvmTarget = JvmTarget.fromTarget(java.targetCompatibility.toString())
}
