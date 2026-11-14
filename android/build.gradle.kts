// Listing every plugin here (apply false) keeps one plugin classpath for all modules.
// AGP 9 compiles Kotlin itself ("built-in Kotlin"), so Android modules do not apply
// org.jetbrains.kotlin.android; the kotlin-jvm entry pins the Kotlin Gradle Plugin version.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.compose) apply false
    alias(libs.plugins.cyclonedx) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.spotless)
}

spotless {
    val ktlintVersion = libs.versions.ktlint.get()
    kotlin {
        target("**/src/**/*.kt")
        targetExclude("**/build/**")
        ktlint(ktlintVersion).editorConfigOverride(
            mapOf(
                "ktlint_code_style" to "android_studio",
                // Compose functions are PascalCase by convention.
                "ktlint_function_naming_ignore_when_annotated_with" to "Composable",
            ),
        )
        endWithNewline()
    }
    kotlinGradle {
        target("**/*.gradle.kts")
        targetExclude("**/build/**")
        ktlint(ktlintVersion)
    }
}
