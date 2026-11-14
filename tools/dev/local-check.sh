#!/usr/bin/env bash
# Local checks for agents whose sandbox cannot reach dl.google.com / jitpack.io (see docs/agents/lessons.md L-006).
#
# Runs Spotless (ktlint) and the unit tests of the PURE-KOTLIN modules with a throw-away Gradle build
# that only needs Maven Central and the Gradle Plugin Portal. Android modules are built by CI only.
#
# Usage: tools/dev/local-check.sh [apply]   # "apply" runs spotlessApply first
# Needs: a local Gradle 8.x (the -c flag used below was removed in Gradle 9) on PATH or
# GRADLE=/path/to/gradle, and JDK 17+.
set -euo pipefail

REPO="$(cd "$(dirname "$0")/../.." && pwd)"
ANDROID="$REPO/android"
WORK="${LOCAL_CHECK_DIR:-${TMPDIR:-/tmp}/afterlens-local-check}"
GRADLE="${GRADLE:-gradle}"
# Pure JVM modules (no Android plugin). Keep in sync with android/settings.gradle.kts.
JVM_MODULES="${JVM_MODULES:-core:model core:common core:stream core:security core:http}"

mkdir -p "$WORK"
modules_kts=""
for m in $JVM_MODULES; do
  dir="$ANDROID/${m//://}"
  [ -f "$dir/build.gradle.kts" ] || continue
  modules_kts+="include(\":$m\"); project(\":$m\").projectDir = file(\"$dir\")"$'\n'
done

cat > "$WORK/settings.gradle.kts" <<KTS
pluginManagement { repositories { gradlePluginPortal(); mavenCentral() } }
dependencyResolutionManagement {
    repositories { mavenCentral() }
    versionCatalogs { create("libs") { from(files("$ANDROID/gradle/libs.versions.toml")) } }
}
rootProject.name = "local-check"
rootProject.projectDir = file("$ANDROID")
rootProject.buildFileName = java.io.File("$ANDROID").toPath().relativize(java.io.File("$WORK/check.gradle.kts").toPath()).toString()
$modules_kts
KTS

cat > "$WORK/check.gradle.kts" <<'KTS'
plugins {
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.spotless)
}
spotless {
    val ktlintVersion = libs.versions.ktlint.get()
    kotlin {
        target(fileTree(projectDir) { include("**/src/**/*.kt"); exclude("**/build/**") })
        ktlint(ktlintVersion).editorConfigOverride(
            mapOf(
                "ktlint_code_style" to "android_studio",
                "ktlint_function_naming_ignore_when_annotated_with" to "Composable",
            ),
        )
        endWithNewline()
    }
    kotlinGradle {
        target(fileTree(projectDir) { include("**/*.gradle.kts"); exclude("**/build/**") })
        ktlint(ktlintVersion)
    }
}
KTS

tasks=()
[ "${1:-}" = "apply" ] && tasks+=(spotlessApply)
tasks+=(spotlessCheck)
for m in $JVM_MODULES; do
  [ -f "$ANDROID/${m//://}/build.gradle.kts" ] && tasks+=(":$m:test")
done

# Maven Central sometimes answers 429 (rate limit) to sandboxes: retry a few times.
for attempt in 1 2 3 4; do
  if "$GRADLE" -c "$WORK/settings.gradle.kts" --project-cache-dir "$WORK/.gradle" --console=plain "${tasks[@]}" > "$WORK/out.txt" 2>&1; then
    grep -E "BUILD SUCCESSFUL" "$WORK/out.txt"
    # buildSrc (release version/signing helpers) is its own small build with its own tests.
    if [ -f "$ANDROID/buildSrc/build.gradle.kts" ]; then
      if ! "$GRADLE" -p "$ANDROID/buildSrc" --project-cache-dir "$WORK/.gradle-buildsrc" --console=plain test \
        > "$WORK/out-buildsrc.txt" 2>&1; then
        grep -vE "JAVA_TOOL_OPTIONS" "$WORK/out-buildsrc.txt" | tail -40; exit 1
      fi
      echo "buildSrc tests: BUILD SUCCESSFUL"
    fi
    exit 0
  fi
  grep -q "Could not resolve" "$WORK/out.txt" || break
  echo "dependency download failed (attempt $attempt), retrying..."; sleep 10
done
grep -vE "JAVA_TOOL_OPTIONS" "$WORK/out.txt" | tail -40
exit 1
