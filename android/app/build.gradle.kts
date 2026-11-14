import io.github.vanowarna.afterlens.buildlogic.AfterlensVersion
import io.github.vanowarna.afterlens.buildlogic.ReleaseSigning
import org.cyclonedx.gradle.CyclonedxDirectTask
import org.cyclonedx.model.Component

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose)
    alias(libs.plugins.cyclonedx)
}

// The private release key comes from four environment variables (only the release workflow sets
// them). None set: release builds are unsigned. Some set: the build fails. Never the debug key.
val releaseSigning = ReleaseSigning.fromEnvironment { providers.environmentVariable(it).orNull }

android {
    namespace = "io.github.vanowarna.afterlens"
    compileSdk = 37

    defaultConfig {
        applicationId = "io.github.vanowarna.afterlens"
        minSdk = 26
        targetSdk = 36
        // Literal values on purpose: F-Droid's update checker reads them from this file at the tag.
        // A release commit on release/x.y.z bumps both before tagging (doc 10, "Release versions").
        // Between releases: "0.0.0-dev" / 1. Scheme (checked below): 1.0.0-rc.1 = 1000001,
        // 1.0.0 = 1000099, i.e. (MAJOR*10000 + MINOR*100 + PATCH) * 100 + (rc N, or 99 when final).
        versionCode = 1
        versionName = "0.0.0-dev"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    // Fails the build when versionCode doesn't match versionName, or when a release build's tag
    // (-PafterlensExpectedVersion=1.0.0, set by release-android.yml) differs from versionName.
    val appVersion = AfterlensVersion.checkLiteral(defaultConfig.versionName!!, defaultConfig.versionCode!!)
    AfterlensVersion.checkTag(providers.gradleProperty(AfterlensVersion.EXPECTED_PROPERTY).orNull, appVersion.name)

    signingConfigs {
        // A fixed, public debug key (password "android"), so every CI build of the debug app can
        // be installed over the previous one. It signs ONLY the debug app
        // (io.github.vanowarna.afterlens.debug); release builds use the private key below.
        getByName("debug") {
            storeFile = file("debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
        releaseSigning?.let { key ->
            create("release") {
                storeFile = file(key.storeFile)
                storePassword = key.storePassword
                keyAlias = key.keyAlias
                keyPassword = key.keyPassword
            }
        }
    }

    buildTypes {
        debug {
            // Lets a debug build sit next to a release build on the same phone (doc 08 §8).
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
        release {
            // Unsigned (null) unless the four AFTERLENS_* variables are set; never the debug key.
            signingConfig = if (releaseSigning != null) signingConfigs.getByName("release") else null
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // Reproducible builds (doc 12 §7): no git commit file in the APK, so a build from a
            // source tarball or a patched checkout (F-Droid) is byte-identical to ours.
            vcsInfo {
                include = false
            }
        }
    }
    // No Google-encrypted dependency report in the APK signing block or the bundle: F-Droid
    // rejects it and nobody else can read it (doc 12 §7).
    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        buildConfig = true
        compose = true
    }
    lint {
        abortOnError = true
        checkDependencies = true
        // "A newer version is available" checks are handled by Dependabot, not by the build.
        disable += setOf("GradleDependency", "NewerVersionAvailable", "AndroidGradlePluginVersion", "OldTargetApi")
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(project(":core:common"))
    implementation(project(":core:designsystem"))
    implementation(project(":core:model"))
    implementation(project(":core:security"))
    implementation(project(":core:server"))
    implementation(project(":core:stream"))
    implementation(project(":feature:diagnostics"))
    implementation(project(":feature:live"))

    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.kotlinx.coroutines.android)

    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}

// CycloneDX SBOM of what ships in the release app (doc 12 §2, D-54): ./gradlew :app:cyclonedxDirectBom
tasks.named<CyclonedxDirectTask>("cyclonedxDirectBom") {
    includeConfigs = listOf("releaseRuntimeClasspath")
    projectType = Component.Type.APPLICATION
    componentGroup = "io.github.vanowarna"
    componentName = "afterlens"
    componentVersion = android.defaultConfig.versionName
    jsonOutput = layout.buildDirectory.file("reports/sbom/afterlens.cdx.json")
    xmlOutput.convention(null as RegularFile?)
}
