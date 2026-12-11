import org.gradle.api.publish.PublishingExtension
import org.gradle.api.publish.maven.MavenPublication

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.kmp.library) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.multiplatform) apply false
    alias(libs.plugins.ksp) apply false
}

allprojects {
    group = providers.gradleProperty("group").getOrElse("com.github.liujingxing.rxhttp")
    version = providers.gradleProperty("version").getOrElse("4.0.0-SNAPSHOT")
}

subprojects {
    pluginManager.withPlugin("java") {
        if (!pluginManager.hasPlugin("org.jetbrains.kotlin.multiplatform")) {
            pluginManager.apply("maven-publish")
            val javaComponent = components["java"]

            extensions.configure<PublishingExtension> {
                publications {
                    create<MavenPublication>("release") {
                        from(javaComponent)
                    }
                }
            }
        }
    }

    pluginManager.withPlugin("maven-publish") {
        extensions.configure<PublishingExtension> {
            repositories.maven {
                name = "verification"
                url = rootProject.layout.buildDirectory.dir("verification-repository").get().asFile.toURI()
            }
        }
    }
}
