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
include(":shared", ":java-consumer")
