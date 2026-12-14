/**
 * - Author: liujingxing
 * - Date: 2026-12-11 18:04:21 (UTC+08:00)
 * - AI Tool: OpenAI Codex
 * - AI Model: `GPT-6.3 Astra`
 */

pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

val rxhttpRepository = providers.gradleProperty("rxhttpRepository").getOrElse("../build/verification-repository")

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        exclusiveContent {
            forRepository {
                maven {
                    url = uri(settingsDir.resolve(rxhttpRepository))
                    // POM 验证模式禁止 Gradle 元数据替代 Maven 依赖解析。
                    if (providers.gradleProperty("rxhttpMavenPom").isPresent) {
                        metadataSources {
                            mavenPom()
                            ignoreGradleMetadataRedirection()
                        }
                    }
                }
            }
            filter { includeGroup("io.github.liujingxing") }
        }
        google()
        mavenCentral()
    }
    versionCatalogs.create("libs") {
        from(files("../gradle/libs.versions.toml"))
    }
}

rootProject.name = "rxhttp-consumers"
include(":shared", ":jvm-consumer")
