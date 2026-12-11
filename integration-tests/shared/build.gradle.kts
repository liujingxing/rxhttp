import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinCompilationTask

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kmp.library)
    alias(libs.plugins.ksp)
}

val rxHttpVersion = providers.gradleProperty("rxhttpVersion").getOrElse("4.0.0-SNAPSHOT")

kotlin {
    jvm {
        compilerOptions.jvmTarget = JvmTarget.JVM_1_8
    }
    android {
        namespace = "rxhttp.verification.shared"
        compileSdk = 37
        minSdk = 23
        compilerOptions.jvmTarget = JvmTarget.JVM_1_8
        withHostTestBuilder {
            sourceSetTreeName = "test"
        }
    }
    iosArm64()
    iosSimulatorArm64()

    sourceSets {
        commonMain {
            kotlin.srcDir(layout.buildDirectory.dir("generated/ksp/metadata/commonMain/kotlin"))
            dependencies {
                implementation("com.github.liujingxing.rxhttp:rxhttp:$rxHttpVersion")
            }
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation(libs.kotlinx.coroutines.test)
            implementation(libs.ktor.client.mock)
        }
    }
}

dependencies {
    add("kspCommonMainMetadata", "com.github.liujingxing.rxhttp:rxhttp-compiler:$rxHttpVersion")
}

ksp {
    arg("rxhttp_platform", "common")
    arg("rxhttp_package", "rxhttp.verification.generated")
}

val commonProcessor = "kspCommonMainKotlinMetadata"
tasks.withType<KotlinCompilationTask<*>>().configureEach {
    dependsOn(commonProcessor)
}
tasks.matching { it.name.startsWith("ksp") && it.name != commonProcessor }.configureEach {
    dependsOn(commonProcessor)
}

tasks.withType<JavaCompile>().configureEach {
    options.release = 8
}
