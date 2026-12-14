import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.jvm)
}

dependencies {
    implementation(fileTree("libs") { include("*.jar") })
    implementation(libs.kotlinpoet)
    implementation(libs.kotlinpoet.ksp)
//    implementation(libs.rxhttp.annotation)
    implementation(projects.rxhttpAnnotation)
    implementation(libs.symbol.processing.api)

    testImplementation(libs.junit)
}

val jdkVersion = providers.gradleProperty("jdk_version").get()

java {
    sourceCompatibility = JavaVersion.toVersion(jdkVersion)
    targetCompatibility = JavaVersion.toVersion(jdkVersion)
}

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_1_8
    }
}
