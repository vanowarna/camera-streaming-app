// buildSrc holds small, unit-tested helpers for the build scripts (release version and signing).
// Its tests run with `./gradlew -p buildSrc test` (CI's unit-test step does this).
dependencyResolutionManagement {
    repositories {
        mavenCentral()
    }
    versionCatalogs {
        create("libs") {
            from(files("../gradle/libs.versions.toml"))
        }
    }
}

rootProject.name = "buildSrc"
