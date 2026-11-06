// Android implementation of StreamEngine: RootEncoder (encoder/GL) + our fork of RTSP-Server
// in the `rtsp` package (ADR-0002, D-84).
// Feature modules must not depend on this module directly; the app wires it in.
plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "io.github.vanowarna.afterlens.core.server"
    compileSdk = 37

    defaultConfig {
        minSdk = 26
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    api(project(":core:stream"))
    implementation(project(":core:common"))
    implementation(libs.rootencoder.library)
    implementation(project(":core:security"))
    // Snapshot/MJPEG server (ADR-0005); api so the app sees HttpClientInfo.
    api(project(":core:http"))
    implementation(libs.kotlinx.coroutines.android)
}
