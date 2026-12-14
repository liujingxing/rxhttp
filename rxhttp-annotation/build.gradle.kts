import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    `java-library`
    alias(libs.plugins.kotlin.jvm)
}

dependencies {
    implementation(fileTree("libs") { include("*.jar") })

    // 仅测试使用 Kotlin，避免将标准库加入发布依赖。
    compileOnly(kotlin("stdlib"))
    testImplementation(kotlin("stdlib"))
    testImplementation(libs.junit)
}

val jdkVersion = providers.gradleProperty("jdk_version").get()

java {
    sourceCompatibility = JavaVersion.toVersion(jdkVersion)
    targetCompatibility = JavaVersion.toVersion(jdkVersion)
}

kotlin.compilerOptions {
    jvmTarget = JvmTarget.fromTarget(java.targetCompatibility.toString())
}
