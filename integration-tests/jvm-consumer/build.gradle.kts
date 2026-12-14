import org.jetbrains.kotlin.gradle.dsl.JvmTarget

/**
 * - Author: liujingxing
 * - Date: 2026-12-11 18:04:21 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */

plugins {
    alias(libs.plugins.ksp)
    alias(libs.plugins.kotlin.jvm)
}

val rxHttpVersion = providers.gradleProperty("rxhttpVersion").getOrElse("4.0.0-SNAPSHOT")

java {
    sourceCompatibility = JavaVersion.VERSION_1_8
    targetCompatibility = JavaVersion.VERSION_1_8
}

// 按 JVM 1.8 编译 KSP 生成的请求构建器。
kotlin.compilerOptions.jvmTarget = JvmTarget.JVM_1_8

dependencies {
    implementation("io.github.liujingxing:rxhttp-jvm:$rxHttpVersion")
    ksp("io.github.liujingxing:rxhttp-compiler:$rxHttpVersion")
    testImplementation(libs.junit)
    testImplementation(libs.ktor.client.mock)
}

tasks.withType<JavaCompile>().configureEach {
    options.release = 8
}
