# ADR-0003: Build tooling for an agent-built, CI-verified Android project

- Status: Accepted
- Date: 2026-10-13
- Phase: P1

## Context

Agents develop Afterlens in a sandbox that cannot reach `dl.google.com` (Android SDK, Google Maven) or `jitpack.io`. Android modules can therefore only be built in GitHub Actions. Every extra moving part in the build (code generation, convention plugins, toolchain downloads) adds CI round-trips when something breaks. The design docs (08, 10, 16) planned Hilt, detekt, Gradle convention plugins and JDK toolchains.

## Decision

| Topic | Decision | Revisit |
|---|---|---|
| Versions | AGP **9.3.2**, Gradle **9.7.1** (checksum-pinned wrapper), Kotlin **2.4.10**, **compileSdk 37** (required by RTSP-Server 1.4.3's AAR metadata, found in P2 CI), **targetSdk 36**, minSdk **26**. These were checked against projects building in CI on 2026-10-13 (RootEncoder, RTSP-Server, Now in Android). | Dependabot |
| Kotlin on Android | AGP 9 **built-in Kotlin**: Android modules do not apply `org.jetbrains.kotlin.android`; `kotlin-jvm` (apply false) pins the Kotlin Gradle Plugin version. | — |
| JDK | Java 17 target via `compileOptions` + `compilerOptions.jvmTarget`, **no toolchains** (no JDK downloads needed; CI installs JDK 17). | — |
| Dependency injection | **Manual DI** (constructor injection + one small app container), no Hilt/KSP for now. D-32 is deferred. | When there are more than ~10 injectable services (P5–P7) |
| detekt | **Deferred.** detekt 1.23 is built for older Kotlin, and 2.0 is still alpha. ktlint (Spotless) + Android Lint run now. | When detekt 2.0 is stable |
| Convention plugins (`build-logic`) | **Deferred.** Each module has a short explicit `build.gradle.kts`. | When there are 10+ Android modules |
| Modules | Added when a phase needs them, not all up front. | — |
| Fonts | Platform fallbacks (Roboto / Roboto Mono) until bundled Inter/JetBrains Mono in P9. | P9 |
| Local verification | `tools/dev/local-check.sh` runs Spotless and the pure-Kotlin modules' tests without Google/JitPack access. | — |

## Consequences

- Faster, more predictable CI iterations for agents; a slightly less "enterprise" build layout for now.
- Pure-Kotlin logic (models, state machines, parsers) should live in JVM modules so it can be tested locally and quickly.
- Docs 08 and 10 keep the original targets; this ADR records the deviations and when to revisit them.
