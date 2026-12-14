import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kmp.library)
    `maven-publish`
}

val generateRxHttpVersion = tasks.register<Copy>("generateRxHttpVersion") {
    from("src/main/java-templates")
    into(layout.buildDirectory.dir("generated/sources/rxhttp-version"))
    expand("projectVersion" to project.version.toString())
    filteringCharset = "UTF-8"
}

kotlin {
    // 插件状态在公共代码声明，各平台分别提供并发安全的实现。
    compilerOptions.freeCompilerArgs.add("-Xexpect-actual-classes")
    jvm {
        compilerOptions.jvmTarget = JvmTarget.JVM_1_8
    }
    android {
        namespace = "rxhttp"
        compileSdk = 37
        minSdk = 23
        compilerOptions.jvmTarget = JvmTarget.JVM_1_8
        withHostTestBuilder {
            sourceSetTreeName = "test"
        }
        optimization {
            consumerKeepRules.apply {
                publish = true
                file("consumer-proguard-rules.pro")
            }
        }
    }
    iosArm64()
    iosSimulatorArm64()

    applyDefaultHierarchyTemplate()

    sourceSets {
        commonMain {
            kotlin.srcDir(generateRxHttpVersion)
            dependencies {
                api(projects.rxhttpAnnotation)
                api(libs.ktor.client.core)
                api(libs.ktor.client.content.negotiation)
                api(libs.ktor.serialization.kotlinx.json)
                api(libs.ktor.client.logging)
                api(libs.kotlinx.coroutines.core)
                api(libs.kotlinx.io.core)
                api(libs.kotlinx.serialization.json)
            }
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation(libs.kotlinx.coroutines.test)
            implementation(libs.ktor.client.mock)
        }
        jvmTest.dependencies {
            implementation(libs.junit)
            implementation(libs.gson)
            implementation(libs.ktor.serialization.gson)
        }
        val jvmAndAndroidMain = create("jvmAndAndroidMain") {
            dependsOn(commonMain.get())
        }
        jvmMain {
            dependsOn(jvmAndAndroidMain)
            dependencies {
                implementation(libs.ktor.client.apache5)
            }
        }
        androidMain {
            dependsOn(jvmAndAndroidMain)
            dependencies {
                implementation(libs.ktor.client.android)
            }
        }
        iosMain.dependencies {
            implementation(libs.ktor.client.darwin)
        }
    }
}

tasks.withType<JavaCompile>().configureEach {
    options.release = 8
}
