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
        }
        val jvmAndAndroidMain = create("jvmAndAndroidMain") {
            dependsOn(commonMain.get())
            dependencies {
                api(libs.gson)
            }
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
