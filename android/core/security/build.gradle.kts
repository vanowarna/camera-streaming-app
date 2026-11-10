// RTSP authentication and credentials (doc 07). Pure Kotlin so it is unit-tested on any machine.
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
    // BlockedAddress (the read-only lockout list) is a model type the app and screens share.
    api(project(":core:model"))
    implementation(project(":core:common"))
    testImplementation(libs.junit4)
}
