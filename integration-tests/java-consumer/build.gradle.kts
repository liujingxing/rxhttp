plugins {
    `java-library`
}

val rxHttpVersion = providers.gradleProperty("rxhttpVersion").getOrElse("4.0.0-SNAPSHOT")

java {
    sourceCompatibility = JavaVersion.VERSION_1_8
    targetCompatibility = JavaVersion.VERSION_1_8
}

dependencies {
    implementation("com.github.liujingxing.rxhttp:rxhttp-jvm:$rxHttpVersion")
    annotationProcessor("com.github.liujingxing.rxhttp:rxhttp-compiler:$rxHttpVersion")
    testImplementation(libs.junit)
}

tasks.withType<JavaCompile>().configureEach {
    options.release = 8
}

tasks.compileJava {
    options.compilerArgs.add("-Arxhttp_android_platform=false")
}
