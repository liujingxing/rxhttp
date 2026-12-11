import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.ksp)
}

android {
    namespace = "com.example.httpsender"
    compileSdk = 37

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_1_8
        targetCompatibility = JavaVersion.VERSION_1_8
        isCoreLibraryDesugaringEnabled = true
    }

    defaultConfig {
        applicationId = "com.example.rxhttp"
        minSdk = 23
        targetSdk = 35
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
        dataBinding = true
    }

    lint {
        abortOnError = false
        checkReleaseBuilds = false
    }
}

kotlin {
    jvmToolchain(17)
    compilerOptions.jvmTarget = JvmTarget.JVM_1_8
}

dependencies {
    coreLibraryDesugaring(libs.desugar.jdk.libs)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.recyclerview)
    implementation(libs.androidx.constraintlayout)
    implementation(libs.github.magicindicator)
    implementation(libs.androidx.fragment.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.livedata.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.ktx)
    implementation(libs.androidx.lifecycle.service)

    implementation(projects.rxhttp)
    ksp(projects.rxhttpCompiler)

//    implementation(libs.rxhttp)
//    ksp(libs.rxhttp.compiler)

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
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    implementation(libs.utilcodex)

}
