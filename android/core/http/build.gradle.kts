// Snapshot and MJPEG HTTP server (F-10, F-11, ADR-0005). Pure Kotlin on java.net sockets, so it
// is unit-tested on any machine (tools/dev/local-check.sh); the Android frame grabber that feeds
// it lives in :core:server.
plugins {
    alias(libs.plugins.kotlin.jvm)
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    api(project(":core:security"))
    implementation(project(":core:common"))
    testImplementation(libs.junit4)
}
