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
| `android-ci.yml` | PR, push develop | spotless + detekt + lint → unit tests → assembleDebug artifact | P1 |
| `android-conformance.yml` | PR (android paths), nightly | Integration tests + emulator tests + ffprobe suite | P2 |
| `fuzz.yml` | nightly | Parser fuzzing | P5 |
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

```yaml
name: release-android
on:
  push:
    tags: ["v*"]
permissions:
  contents: write
  id-token: write
  attestations: write
jobs:
  release:
    runs-on: ubuntu-24.04
    environment: release            # requires manual approval
    defaults: { run: { working-directory: android } }
    steps:
      - uses: actions/checkout@v4
      - uses: actions/setup-java@v4
        with: { distribution: temurin, java-version: "17" }
      - uses: gradle/actions/setup-gradle@v4
        with: { cache-read-only: true }
      - name: Decode keystore
        run: echo "$KEYSTORE_B64" | base64 -d > "$RUNNER_TEMP/release.jks"
        env: { KEYSTORE_B64: "${{ secrets.ANDROID_KEYSTORE_B64 }}" }
      - name: Build signed release
        env:
          AFTERLENS_KEYSTORE: ${{ runner.temp }}/release.jks
          AFTERLENS_KEYSTORE_PASSWORD: ${{ secrets.ANDROID_KEYSTORE_PASSWORD }}
          AFTERLENS_KEY_ALIAS: ${{ secrets.ANDROID_KEY_ALIAS }}
          AFTERLENS_KEY_PASSWORD: ${{ secrets.ANDROID_KEY_PASSWORD }}
        run: ./gradlew :app:assembleRelease :app:bundleRelease :app:cyclonedxBom
      - name: Collect artifacts
        run: |
          mkdir -p ../dist
          cp app/build/outputs/apk/release/*.apk ../dist/afterlens-${GITHUB_REF_NAME}.apk
          cp app/build/outputs/bundle/release/*.aab ../dist/afterlens-${GITHUB_REF_NAME}.aab
          cp app/build/reports/bom.json ../dist/afterlens-${GITHUB_REF_NAME}.sbom.cdx.json
          cd ../dist && sha256sum * > SHA256SUMS
      - uses: actions/attest-build-provenance@v2
        with: { subject-path: "dist/*.apk" }
      - uses: softprops/action-gh-release@v2
        with:
          files: dist/*
          generate_release_notes: true
          prerelease: ${{ contains(github.ref_name, '-') }}
      - if: always()
        run: rm -f "$RUNNER_TEMP/release.jks"
```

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
| `ANDROID_KEYSTORE_B64` + passwords + alias | Environment `release` secrets | Encrypted copy (e.g. a 7-Zip AES-256 or age-encrypted file) on **two** offline media (a USB stick + a password manager attachment), passphrase stored separately |
| Play service account JSON (later) | Environment `release` | Password manager |
| App Store Connect API key (later) | Environment `release-ios` | Password manager |

Losing the Android signing key means users can't update the F-Droid/GitHub build. For Play, use **Play App Signing** (Google holds the app key; we hold the upload key, which is resettable).

Key generation (one time, on your computer, by following doc 18):

```bash
keytool -genkeypair -v -keystore afterlens-release.jks -alias afterlens \
  -keyalg EC -groupname secp256r1 -validity 10000   # or RSA 4096
base64 -w0 afterlens-release.jks > keystore.b64       # paste into the GitHub secret
```

## 5. Versioning and changelog

Tags `vMAJOR.MINOR.PATCH[-rc.N]`. `versionName` is read from the tag (`git describe`); `versionCode` is computed (D-44). The CHANGELOG is generated from Conventional Commits (release-please or git-cliff, [ADR in Phase 10]).

## 6. Cost and time control

- Concurrency groups cancel superseded runs.
- Path filters (D-51).
- The Gradle cache is written only from `develop`.
- Emulator tests run on PRs touching Android code + nightly, not on docs PRs.
- macOS jobs only on iOS changes; `timeout-minutes` on every job.
