import org.gradle.api.plugins.JavaPluginExtension
import org.gradle.api.publish.PublishingExtension
import org.gradle.api.publish.maven.MavenPublication
import org.gradle.api.publish.maven.tasks.PublishToMavenRepository
import org.gradle.api.tasks.Delete
import org.gradle.api.tasks.bundling.Jar
import org.gradle.api.tasks.bundling.Zip
import org.gradle.plugins.signing.SigningExtension
import java.io.File
import java.security.MessageDigest

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.kmp.library) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.multiplatform) apply false
    alias(libs.plugins.ksp) apply false
}

val centralGroup = "io.github.liujingxing"
val publicationGroup = providers.gradleProperty("group").getOrElse(centralGroup)
val publicationVersion = providers.gradleProperty("version").getOrElse("4.0.0-SNAPSHOT")
val centralRelease = providers.gradleProperty("centralRelease").isPresent
val signingKey = providers.gradleProperty("signingInMemoryKey")
val signingPassword = providers.gradleProperty("signingInMemoryKeyPassword")
val projectUrl = "https://github.com/liujingxing/rxhttp"
val projectReadme = layout.projectDirectory.file("README.md")
val projectLicense = layout.projectDirectory.file("LICENSE")
val centralStaging = layout.buildDirectory.dir("central-staging")
val centralGroupPath = centralGroup.replace('.', '/')

if (centralRelease) {
    require(publicationGroup == centralGroup) { "Central releases use the $centralGroup namespace." }
    require(providers.gradleProperty("version").isPresent && !publicationVersion.endsWith("-SNAPSHOT", true)) {
        "Set -Pversion to a release version when using -PcentralRelease."
    }
    require(!signingKey.orNull.isNullOrBlank()) {
        "Set ORG_GRADLE_PROJECT_signingInMemoryKey for a Central release."
    }
}

allprojects {
    group = publicationGroup
    version = publicationVersion
}

val cleanCentralStaging = tasks.register<Delete>("cleanCentralStaging") {
    delete(centralStaging)
}

val validateCentralStaging = tasks.register("validateCentralStaging") {
    doLast {
        check(centralRelease) { "Use -PcentralRelease and -Pversion to create a Maven Central bundle." }
        val repository = centralStaging.get().asFile
        val artifacts = mapOf(
            "rxhttp" to "jar",
            "rxhttp-android" to "aar",
            "rxhttp-jvm" to "jar",
            "rxhttp-iosarm64" to "klib",
            "rxhttp-iossimulatorarm64" to "klib",
            "rxhttp-annotation" to "jar",
            "rxhttp-annotation-jvm" to "jar",
            "rxhttp-annotation-iosarm64" to "klib",
            "rxhttp-annotation-iossimulatorarm64" to "klib",
            "rxhttp-compiler" to "jar",
            "converter-fastjson" to "jar",
            "converter-jackson" to "jar",
            "converter-moshi" to "jar",
            "converter-protobuf" to "jar",
            "converter-serialization" to "jar",
            "converter-simplexml" to "jar",
        )
        val files = artifacts.flatMap { (artifact, extension) ->
            val directory = repository.resolve("$centralGroupPath/$artifact/$publicationVersion")
            val baseName = "$artifact-$publicationVersion"
            listOf(
                "$baseName.$extension",
                "$baseName.pom",
                "$baseName.module",
                "$baseName-sources.jar",
                "$baseName-javadoc.jar",
            ).map(directory::resolve)
        }
        val missing = files.flatMap { artifact ->
            listOf(artifact, artifact.withSuffix("asc"), artifact.withSuffix("md5"), artifact.withSuffix("sha1"))
        }.filter { !it.isFile || it.length() == 0L }
        check(missing.isEmpty()) {
            missing.joinToString("\n", prefix = "Incomplete Maven Central bundle. Missing files:\n") {
                it.relativeTo(repository).invariantSeparatorsPath
            }
        }
        for (artifact in files) {
            for ((algorithm, suffix) in listOf("MD5" to "md5", "SHA-1" to "sha1")) {
                val checksum = artifact.withSuffix(suffix).readText().trim()
                check(artifact.checksum(algorithm).equals(checksum, ignoreCase = true)) {
                    "Invalid $algorithm checksum for ${artifact.relativeTo(repository).invariantSeparatorsPath}."
                }
            }
        }
    }
}

tasks.register<Zip>("centralBundle") {
    group = "publishing"
    description = "Builds a signed Maven Central upload bundle without uploading it."
    dependsOn(validateCentralStaging)
    destinationDirectory.set(layout.buildDirectory.dir("distributions"))
    archiveFileName.set("rxhttp-$publicationVersion-central.zip")
    isPreserveFileTimestamps = false
    isReproducibleFileOrder = true
    from(centralStaging) {
        include("$centralGroupPath/*/$publicationVersion/**")
        exclude("**/maven-metadata*")
    }
}

subprojects {
    pluginManager.withPlugin("java") {
        if (!pluginManager.hasPlugin("org.jetbrains.kotlin.multiplatform")) {
            pluginManager.apply("maven-publish")
            extensions.configure<JavaPluginExtension> {
                withSourcesJar()
            }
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
        val publishing = extensions.getByType<PublishingExtension>()
        publishing.repositories.maven {
            name = "verification"
            url = rootProject.layout.buildDirectory.dir("verification-repository").get().asFile.toURI()
        }
        if (centralRelease) {
            publishing.repositories.maven {
                name = "centralStaging"
                url = centralStaging.get().asFile.toURI()
            }
        }
        val artifactDescription = when (project.name) {
            "rxhttp" -> "Kotlin Multiplatform HTTP request library built on Ktor."
            "rxhttp-annotation" -> "Annotations for RxHttp request and parser code generation."
            "rxhttp-compiler" -> "KSP and Java annotation processor for RxHttp."
            else -> "Optional ${project.name.removePrefix("converter-")} converter for RxHttp."
        }
        publishing.publications.withType<MavenPublication>().all {
            pom {
                name.set("RxHttp (${project.name})")
                description.set(artifactDescription)
                url.set(projectUrl)
                licenses {
                    license {
                        name.set("The Apache License, Version 2.0")
                        url.set("https://www.apache.org/licenses/LICENSE-2.0.txt")
                    }
                }
                developers {
                    developer {
                        id.set("liujingxing")
                        name.set("liujingxing")
                        url.set("https://github.com/liujingxing")
                    }
                }
                scm {
                    url.set(projectUrl)
                    connection.set("scm:git:$projectUrl.git")
                    developerConnection.set("scm:git:ssh://git@github.com/liujingxing/rxhttp.git")
                }
            }
            if (centralRelease) {
                val publicationName = name
                val documentationJar = tasks.register<Jar>("${publicationName}CentralDocumentationJar") {
                    archiveClassifier.set("javadoc")
                    destinationDirectory.set(layout.buildDirectory.dir("central-docs/$publicationName"))
                    from(projectReadme, projectLicense)
                    isPreserveFileTimestamps = false
                    isReproducibleFileOrder = true
                }
                artifact(documentationJar)
            }
        }
        if (centralRelease) {
            pluginManager.apply("signing")
            extensions.configure<SigningExtension> {
                isRequired = true
                useInMemoryPgpKeys(signingKey.get(), signingPassword.orNull)
                sign(publishing.publications)
            }
            val stagingPublications = tasks.withType<PublishToMavenRepository>().matching {
                it.name.endsWith("ToCentralStagingRepository")
            }
            stagingPublications.configureEach { dependsOn(cleanCentralStaging) }
            validateCentralStaging.configure { dependsOn(stagingPublications) }
        }
    }
}

private fun File.withSuffix(suffix: String): File = resolveSibling("$name.$suffix")

private fun File.checksum(algorithm: String): String {
    val digest = MessageDigest.getInstance(algorithm)
    inputStream().use { input ->
        val buffer = ByteArray(8192)
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            digest.update(buffer, 0, count)
        }
    }
    return digest.digest().toHexString()
}
