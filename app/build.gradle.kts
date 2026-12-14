import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.android.application)
    alias(libs.plugins.ksp)
}

android {
    namespace = "com.example.httpsender"
    // Compose 1.13.1 的运行库和测试库最低要求 Android SDK 37.1。
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
        isCoreLibraryDesugaringEnabled = true
    }

    defaultConfig {
        applicationId = "com.example.rxhttp"
        minSdk = 24
        targetSdk {
            version = release(37)
        }
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }

        debug {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    buildFeatures {
        buildConfig = true
        compose = true
    }

    // Robolectric 需要示例资源和清单来验证 Compose 宿主及应用初始化。
    testOptions.unitTests.isIncludeAndroidResources = true

    lint {
        abortOnError = false
        checkReleaseBuilds = false
    }
}

kotlin {
    jvmToolchain(17)
    compilerOptions.jvmTarget = JvmTarget.JVM_17
}

dependencies {
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.ui.tooling.preview)
    debugImplementation(libs.androidx.compose.ui.tooling)
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.test.manifest)

    coreLibraryDesugaring(libs.desugar.jdk.libs)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.livedata.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.ktx)
    implementation(libs.androidx.lifecycle.service)

    implementation(projects.rxhttp)
    ksp(projects.rxhttpCompiler)

    implementation(libs.okhttp)
    testImplementation(libs.mockwebserver)

//    implementation(libs.rxhttp)
//    ksp(libs.rxhttp.compiler)
//    kapt(libs.rxhttp.compiler)


//    implementation(libs.rxhttp.converter.serialization)
//    implementation(libs.rxhttp.converter.fastjson)
//    implementation(libs.rxhttp.converter.jackson)
//    implementation(libs.rxhttp.converter.moshi)
//    implementation(libs.rxhttp.converter.protobuf)
//    implementation(libs.rxhttp.converter.simplexml)

    implementation(projects.rxhttpConverter.converterSerialization)
    implementation(projects.rxhttpConverter.converterFastjson)
    implementation(projects.rxhttpConverter.converterSimplexml)
    implementation(projects.rxhttpConverter.converterProtobuf)
    implementation(projects.rxhttpConverter.converterMoshi)
    implementation(projects.rxhttpConverter.converterJackson)

    testImplementation(libs.junit)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.robolectric)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)

    testImplementation(libs.kotlin.compile.testing.ksp)
    testImplementation(libs.kotlinpoet)
    testImplementation(libs.kotlinpoet.ksp)
}

// 本地编译测试直接调用 KspProvider，复用应用的处理器依赖。
configurations.testImplementation {
    extendsFrom(configurations.ksp.get())
}
