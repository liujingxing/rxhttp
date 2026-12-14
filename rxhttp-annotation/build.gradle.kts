import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    `maven-publish`
}

kotlin {
    jvm {
        compilerOptions.jvmTarget = JvmTarget.JVM_1_8
    }
    sourceSets.jvmTest.dependencies { implementation(libs.junit) }
    iosArm64()
    iosSimulatorArm64()
}

tasks.withType<JavaCompile>().configureEach {
    options.release = 8
}
