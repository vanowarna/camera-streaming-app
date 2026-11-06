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

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        // RootEncoder and RTSP-Server are published only on JitPack (doc 08 §2).
        maven {
            url = uri("https://jitpack.io")
            content { includeGroupByRegex("com\\.github\\.pedroSG94.*") }
        }
    }
}

rootProject.name = "afterlens"

// Modules are added when their phase needs them (doc 03 §2 lists the target set).

include(":app")
include(":core:model")
include(":core:common")
include(":core:designsystem")
include(":core:stream")
include(":core:security")
include(":core:http")
include(":core:server")
include(":feature:live")
include(":feature:diagnostics")
