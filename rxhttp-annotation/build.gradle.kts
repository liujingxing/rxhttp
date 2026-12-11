import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    `java-library`
    alias(libs.plugins.kotlin.jvm)
}

dependencies {
    implementation(fileTree("libs") { include("*.jar") })

    // 仅测试使用 Kotlin，避免将标准库加入发布依赖。
    compileOnly(kotlin("stdlib"))
    testImplementation(libs.junit)
}

// 测试运行时复用标准库，保持发布依赖不变。
configurations.testImplementation {
    extendsFrom(configurations.compileOnly.get())
}

val jdkVersion = providers.gradleProperty("jdk_version").get()

java {
    sourceCompatibility = JavaVersion.toVersion(jdkVersion)
    targetCompatibility = JavaVersion.toVersion(jdkVersion)
}


kotlin {
    sourceSets.named("main") {
        kotlin.srcDir("src/commonMain/kotlin")
    }
    compilerOptions.jvmTarget = JvmTarget.JVM_1_8
}
