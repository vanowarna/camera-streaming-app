# 12 — CI/CD Specification

| Field | Value |
|---|---|
| Purpose | All GitHub Actions workflows, security scanning, release signing, secrets and cost control |
| Status | Approved. The YAML here is the reference; agents create the files in the phases listed. |
| Version | 1.0.0 |

## Decisions

| ID | Decision |
|---|---|
| D-50 | GitHub Actions only. The repo is public, so standard runners (including macOS) are free [VERIFY GitHub docs]. |
| D-51 | Path filters: Android jobs run only when `android/**`, `tools/**` or a workflow changes; iOS only for `ios/**`. Docs-only PRs run only the docs checks. |
| D-52 | Third-party actions are **pinned to a full commit SHA** (Renovate keeps them updated). The tags below are shown for readability; agents must replace them with SHAs. |
| D-53 | Release signing happens only in the `release` workflow in the protected `release` environment (manual approval by the owner). |
| D-54 | Every release has: a signed APK, a SHA-256 checksum file, a CycloneDX SBOM and GitHub build-provenance attestation. |

## 1. Workflow overview

| File | Trigger | Jobs | Phase |
|---|---|---|---|
| `docs.yml` | PR/push touching `**.md` | markdownlint, lychee links | P0 |
| `pr-hygiene.yml` | PR | Conventional PR title, DCO check, actionlint | P0 |
| `codeql.yml` | PR, push develop/main, weekly | CodeQL (actions; java-kotlin from P1; swift from P11) | P0 |
| `dependency-review.yml` | PR | `actions/dependency-review-action`, fail on high severity / disallowed licences | P0 |
| `android-ci.yml` | PR, push develop | spotless + lint → unit tests (incl. `buildSrc`) → assembleDebug artifact → unsigned R8 `assembleRelease` + SBOM (P10) | P1 |
| `android-conformance.yml` | PR (android paths), nightly | Integration tests + emulator tests + ffprobe suite | P2 |
| `fuzz.yml` | nightly | Parser fuzzing | P5 |
| `android-reproducible.yml` | push develop, PRs touching build config, manual | Unsigned release APK built twice from clean checkouts in two folders; must be byte-identical (§7) | P10 |
| `release-android.yml` | tag `v*` | Signed APK/AAB, SBOM, attestation, GitHub Release, (later) Play upload | P10 |
| `ios-ci.yml` | PR/push (ios paths) | SwiftLint, build, unit tests on simulator, server ffprobe test | P11 |
| `release-ios.yml` | tag `ios-v*` | fastlane → TestFlight | P14 (funded) |

Repo settings (Phase 0): Dependabot alerts + security updates, secret scanning + push protection, Private vulnerability reporting, Actions "Read repository contents" default token permission, "Require approval for first-time contributors".

## 2. Reference YAML

> **Source of truth:** once a workflow exists in `.github/workflows/`, that file wins. The YAML below is the original design; the real files use newer action versions pinned to commit SHAs (e.g. `actions/checkout` v7.0.1).

### `android-ci.yml`

```yaml
name: android-ci
on:
  pull_request:
    paths: ["android/**", "tools/**", ".github/workflows/android-ci.yml"]
  push:
    branches: [develop, main]
    paths: ["android/**", "tools/**", ".github/workflows/android-ci.yml"]
permissions:
  contents: read
concurrency:
  group: android-ci-${{ github.ref }}
  cancel-in-progress: true
defaults:
  run:
    working-directory: android
jobs:
  check:
    runs-on: ubuntu-24.04
    timeout-minutes: 30
    steps:
      - uses: actions/checkout@v4
      - uses: actions/setup-java@v4
        with: { distribution: temurin, java-version: "17" }
      - uses: gradle/actions/setup-gradle@v4
        with:
          cache-read-only: ${{ github.ref != 'refs/heads/develop' }}
      - name: Static analysis
        run: ./gradlew spotlessCheck detekt lintDebug --stacktrace
      - name: Unit tests
        run: ./gradlew testDebugUnitTest --stacktrace
      - name: Build debug APK
        run: ./gradlew :app:assembleDebug
      - uses: actions/upload-artifact@v4
        if: always()
        with:
          name: reports
          path: android/**/build/reports/
          retention-days: 7
      - uses: actions/upload-artifact@v4
        with:
          name: afterlens-debug-apk
          path: android/app/build/outputs/apk/debug/*.apk
          retention-days: 14
```

### `android-conformance.yml`

```yaml
name: android-conformance
on:
  pull_request:
    paths: ["android/**", "tools/conformance/**", ".github/workflows/android-conformance.yml"]
  schedule: [{ cron: "17 3 * * *" }]
  workflow_dispatch:
permissions: { contents: read }
concurrency: { group: conformance-${{ github.ref }}, cancel-in-progress: true }
jobs:
  jvm-integration:
    runs-on: ubuntu-24.04
    timeout-minutes: 30
    steps:
      - uses: actions/checkout@v4
      - uses: actions/setup-java@v4
        with: { distribution: temurin, java-version: "17" }
      - uses: gradle/actions/setup-gradle@v4
      - run: sudo apt-get update && sudo apt-get install -y ffmpeg
      - run: ./gradlew :core:server:integrationTest
        working-directory: android
  emulator:
    runs-on: ubuntu-24.04
    timeout-minutes: 45
    steps:
      - uses: actions/checkout@v4
      - name: Enable KVM
        run: |
          echo 'KERNEL=="kvm", GROUP="kvm", MODE="0666", OPTIONS+="static_node=kvm"' | sudo tee /etc/udev/rules.d/99-kvm4all.rules
          sudo udevadm control --reload-rules && sudo udevadm trigger --name-match=kvm
      - uses: actions/setup-java@v4
        with: { distribution: temurin, java-version: "17" }
      - uses: gradle/actions/setup-gradle@v4
      - run: sudo apt-get update && sudo apt-get install -y ffmpeg
      - uses: reactivecircus/android-emulator-runner@v2
        with:
          api-level: 34
          arch: x86_64
          target: google_apis
          disable-animations: true
          working-directory: android
          script: |
            ./gradlew connectedDebugAndroidTest
            ../tools/conformance/emulator-smoke.sh
```

### `codeql.yml`

```yaml
name: codeql
on:
  pull_request:
  push: { branches: [develop, main] }
  schedule: [{ cron: "23 4 * * 1" }]
permissions:
  contents: read
  security-events: write
jobs:
  analyze:
    runs-on: ubuntu-24.04
    strategy:
      matrix:
        language: [actions] # add java-kotlin in P1 (build-mode: manual with ./gradlew assembleDebug)
    steps:
      - uses: actions/checkout@v4
      - uses: github/codeql-action/init@v3
        with: { languages: "${{ matrix.language }}" }
      - uses: github/codeql-action/analyze@v3
```

### `dependency-review.yml`

```yaml
name: dependency-review
on: pull_request
permissions: { contents: read, pull-requests: write }
jobs:
  review:
    runs-on: ubuntu-24.04
    steps:
      - uses: actions/checkout@v4
      - uses: actions/dependency-review-action@v4
        with:
          fail-on-severity: high
          deny-licenses: GPL-2.0-only, GPL-3.0-only, AGPL-3.0-only, AGPL-3.0-or-later
          comment-summary-in-pr: on-failure
```

### `pr-hygiene.yml`

```yaml
name: pr-hygiene
on:
  pull_request:
    types: [opened, edited, synchronize, reopened]
permissions: { contents: read, pull-requests: read }
jobs:
  title:
    runs-on: ubuntu-24.04
    steps:
      - uses: amannn/action-semantic-pull-request@v5
        env: { GITHUB_TOKEN: "${{ secrets.GITHUB_TOKEN }}" }
  dco:
    runs-on: ubuntu-24.04
    steps:
      - uses: actions/checkout@v4
        with: { fetch-depth: 0 }
      - name: Check Signed-off-by
        run: |
          missing=""
          for c in $(git rev-list --no-merges "origin/${BASE_REF}..HEAD"); do
            git show -s --format=%B "$c" | grep -q '^Signed-off-by:' || missing="$missing $c"
          done
          if [ -n "$missing" ]; then echo "Commits missing DCO sign-off:$missing"; exit 1; fi
        env: { BASE_REF: "${{ github.base_ref }}" }
  actionlint:
    runs-on: ubuntu-24.04
    steps:
      - uses: actions/checkout@v4
      - uses: raven-actions/actionlint@v2
```

### `release-android.yml`

The real file is `.github/workflows/release-android.yml` (P10). What it does, in order:

1. Runs in the **`release` environment**, so it waits for the owner's approval (D-53).
2. Checks the tag is `vMAJOR.MINOR.PATCH` or `vMAJOR.MINOR.PATCH-rc.N` and that all four secrets exist (`ANDROID_KEYSTORE_B64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD`); fails with a clear message otherwise.
3. Checks the tag equals the literal `versionName` in `android/app/build.gradle.kts` (doc 10 §11). The workflow never overrides the version; Gradle also fails if `-PafterlensExpectedVersion` differs or the versionCode doesn't match the versionName.
4. Decodes the keystore into `$RUNNER_TEMP` and checks it opens with the password.
5. Builds `:app:assembleRelease :app:bundleRelease :app:cyclonedxDirectBom` with **no Gradle cache** (`cache-disabled`, `--no-build-cache`). Signing comes from `AFTERLENS_KEYSTORE`, `AFTERLENS_KEYSTORE_PASSWORD`, `AFTERLENS_KEY_ALIAS`, `AFTERLENS_KEY_PASSWORD` (`android/buildSrc/.../ReleaseSigning.kt`: all four or none; none = unsigned build; never the debug key).
6. Verifies the APK with `apksigner verify --print-certs` (fails on a debug certificate), the versionName with `aapt2 dump badging`, and the AAB with `jarsigner -verify`. The certificate SHA-256 goes into the job summary.
7. Collects `afterlens-<version>.apk`, `.aab`, `.sbom.cdx.json`, `-mapping.txt` and `SHA256SUMS`.
8. `actions/attest-build-provenance` on the APK and AAB (Sigstore, stored by GitHub).
9. `gh release create` with the `## [<version>]` section of `CHANGELOG.md` followed by GitHub's generated notes; **pre-release when the tag contains `-`**.
10. Deletes the decoded key (always).

Every action is pinned to a commit SHA. The job has `contents: write`, `id-token: write`, `attestations: write`; the workflow default is `contents: read`.

### `ios-ci.yml` (Phase 11)

```yaml
name: ios-ci
on:
  pull_request: { paths: ["ios/**", ".github/workflows/ios-ci.yml"] }
  push: { branches: [develop, main], paths: ["ios/**"] }
permissions: { contents: read }
concurrency: { group: ios-${{ github.ref }}, cancel-in-progress: true }
jobs:
  build-test:
    runs-on: macos-15
    timeout-minutes: 40
    defaults: { run: { working-directory: ios } }
    steps:
      - uses: actions/checkout@v4
      - run: brew install xcodegen swiftlint ffmpeg
      - run: swiftlint --strict
      - run: xcodegen generate
      - run: |
          xcodebuild test -scheme Afterlens \
            -destination 'platform=iOS Simulator,name=iPhone 16' \
            -resultBundlePath TestResults CODE_SIGNING_ALLOWED=NO
      - run: swift test --package-path Packages/AfterlensServer
```

### `docs.yml`

```yaml
name: docs
on:
  pull_request: { paths: ["**/*.md", ".github/workflows/docs.yml"] }
  push: { branches: [develop], paths: ["**/*.md"] }
permissions: { contents: read }
jobs:
  lint:
    runs-on: ubuntu-24.04
    steps:
      - uses: actions/checkout@v4
      - uses: DavidAnson/markdownlint-cli2-action@v19
        with: { globs: "**/*.md" }
      - uses: lycheeverse/lychee-action@v2
        with: { args: "--no-progress --exclude-loopback --exclude 'rtsp://|192\\.168|100\\.x' '**/*.md'", fail: false }
```

## 3. Dependency updates

Renovate (preferred; groups AndroidX/Compose/Kotlin updates and pins action SHAs) **or** Dependabot (`.github/dependabot.yml` for `gradle` in `/android`, `github-actions` in `/`, `swift` in `/ios`), weekly. Phase 0 starts with Dependabot because it needs no app install. Revisit later.

## 4. Secrets and signing-key custody

| Secret | Where | Backup |
|---|---|---|
| `ANDROID_KEYSTORE_B64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD` | Environment `release` secrets (step-by-step: `docs/release/signing-key.md`) | Encrypted copy (e.g. a 7-Zip AES-256 or age-encrypted file) on **two** offline media (a USB stick + a password manager attachment), passphrase stored separately |
| Play service account JSON (later) | Environment `release` | Password manager |
| App Store Connect API key (later) | Environment `release-ios` | Password manager |

Losing the Android signing key means users can't update the F-Droid/GitHub build. For Play, use **Play App Signing** (Google holds the app key; we hold the upload key, which is resettable).

Key generation (one time, on your computer): follow `docs/release/signing-key.md` (RSA 4096, 10000 days, then `base64 -w0` into the `ANDROID_KEYSTORE_B64` secret).

## 5. Versioning and changelog

Tags `vMAJOR.MINOR.PATCH[-rc.N]`. `versionName` and `versionCode` are **literals** in `android/app/build.gradle.kts`, set by a release commit before tagging, because F-Droid's update checker reads them from the file (doc 10 §11). The build checks that the code matches the name (D-44: `1.0.0-rc.1` = 1000001, `1.0.0` = 1000099) and the release workflow checks that the tag matches the name. The CHANGELOG is generated from Conventional Commits (release-please or git-cliff, [ADR in Phase 10]).

## 6. Cost and time control

- Concurrency groups cancel superseded runs.
- Path filters (D-51).
- The Gradle cache is written only from `develop`.
- Emulator tests run on PRs touching Android code + nightly, not on docs PRs.
- macOS jobs only on iOS changes; `timeout-minutes` on every job.

## 7. Release build: R8, SBOM and reproducibility (P10)

**R8.** Release builds use `isMinifyEnabled` and `isShrinkResources`. `android/app/proguard-rules.pro` explains every rule:

- `-dontobfuscate` + `-keepattributes SourceFile,LineNumberTable`: the app is open source, so renaming hides nothing; real names keep crash and diagnostics reports readable, and `RtspStreamEngine.isFromMicrophone()` and the diagnostics report depend on class names. Shrinking and optimisation stay on.
- `-keep class !com.pedro.whip.**,com.pedro.** { *; }`: RootEncoder 2.8.1 ships no consumer rules. Its sources use no reflection, JNI or ServiceLoader, so this is conservative, not required; revisit after v1.0 device testing. WHIP is excluded (unused; it would pull in Bouncy Castle).
- `-dontwarn` only for classes that don't exist on Android and are referenced by code we never run: `java.lang.management.ManagementFactory`/`RuntimeMXBean` (Ktor's `IntellijIdeaDebugDetector`) and `javax.naming.**` (Bouncy Castle's LDAP certificate store). If R8 reports other missing classes, `android-ci` prints AGP's `missing_rules.txt`; add a rule only after finding why the class is missing.
- The release workflow publishes `mapping.txt` so line numbers in stack traces can be mapped back.

**SBOM.** CycloneDX Gradle plugin `org.cyclonedx.bom` 3.5.1 (supports Gradle 8.4+, built with Gradle 9.8), applied to `:app`: `./gradlew :app:cyclonedxDirectBom` writes `app/build/reports/sbom/afterlens.cdx.json` (CycloneDX 1.6, `releaseRuntimeClasspath` only, i.e. what ships in the APK). Covered by D-54; CI builds it on every Android PR.

**Reproducibility.** `android-reproducible.yml` builds the unsigned release APK twice, from two checkouts in different folders, with `--no-build-cache --rerun-tasks` and a stopped daemon in between, and runs `tools/release/compare-apks.py`, which fails unless the files are byte-identical and otherwise lists each differing entry (content or zip metadata). Both APKs are uploaded when it fails, for `diffoscope`. Measures taken:

| Source of difference | Measure |
|---|---|
| `META-INF/version-control-info.textproto` (AGP adds the git commit to release builds) | `vcsInfo.include = false`: a build from a source tarball or a patched checkout (as F-Droid does) would otherwise differ [VERIFY against F-Droid's reproducible-builds docs] |
| Dependency-info block (Google-encrypted list of dependencies in the APK signing block / AAB) | `dependenciesInfo { includeInApk = false; includeInBundle = false }`; F-Droid flags it. Turn `includeInBundle` back on only for a future Play upload if wanted |
| Timestamps in `BuildConfig` | None are added (keep it that way) |
| Build cache / incremental state | Release workflow: no Gradle cache. Check: `--no-build-cache --rerun-tasks` |
| Absolute paths | The two builds run in different folders, so any embedded path shows up as a difference |

F-Droid compares its own unsigned build with our signed APK by copying our signature onto theirs [VERIFY current F-Droid process], so the signed APK from `release-android.yml` must come from the same commit and JDK 17 (Temurin) as its build.
