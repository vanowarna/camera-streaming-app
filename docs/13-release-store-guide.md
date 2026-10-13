# 13 — Release & Store Guide

| Field | Value |
|---|---|
| Purpose | How Afterlens reaches users: GitHub Releases, F-Droid, Google Play, Apple App Store. A step-by-step checklist for a beginner. |
| Status | Approved. Fees and policies change, so re-check every [VERIFY] before each submission. |
| Version | 1.0.0 |

## Decisions

| ID | Decision |
|---|---|
| D-55 | Order of channels: **GitHub Releases → F-Droid → Google Play → App Store (TestFlight first)**. |
| D-56 | One Android codebase and build flavour for all channels (no Play services). |
| D-57 | Rollout: release candidate (`-rc.N`) to testers → stable. Play staged rollout 10% → 50% → 100%. |
| D-79 | Pricing per channel follows doc 21: GitHub/F-Droid free; Google Play USD 4.99 one-time; App Store USD 5.99 one-time. |

## 1. Channel comparison

| | GitHub Releases | F-Droid | Google Play | App Store |
|---|---|---|---|---|
| Cost to us | Free | Free | USD 25 one-time [VERIFY] | USD 99/year [VERIFY] |
| Price to users | Free | Free | **USD 4.99 one-time** | **USD 5.99 one-time** |
| Who builds | Our CI | F-Droid builds from source (or verifies our reproducible build) | Our CI uploads an AAB | Our CI (macOS) uploads an IPA |
| Review | None | Inclusion review (FOSS rules) | Policy review + FGS declaration + data safety | App Review + privacy labels |
| Updates | Users download manually (or via Obtainium) | Automatic via the F-Droid client | Automatic | Automatic |
| Earliest phase | P10 (v1.0) | P10 | When funded (v2) | When funded |

## 2. GitHub Releases (Phase 10)

1. Only after the P10 exit test passes on real phones: open the **first-ever PR to `main`** (`release/1.0.0` → `main`), merge it, and tag `v1.0.0` (doc 10, D-70). Earlier pre-releases (`v0.x`) are tagged on `develop` and published as GitHub pre-releases.
2. The `release-android` workflow waits for your approval in the `release` environment, then publishes the APK, AAB, SBOM and `SHA256SUMS`.
3. Edit the release notes (auto-generated from PR titles).
4. Users install by downloading the APK and allowing "Install unknown apps" for their browser (doc 18 explains).

## 3. F-Droid (Phase 10)

Requirements: 100% FOSS dependencies (✅ by D-34), source-built, no proprietary blobs, no tracking. Anti-features: none expected.
Steps:

1. Add Fastlane-format metadata to the repo: `fastlane/metadata/android/en-US/{title.txt, short_description.txt, full_description.txt, images/icon.png, images/phoneScreenshots/*.png, changelogs/<versionCode>.txt}`. F-Droid reads this automatically.
2. Make builds reproducible (no timestamps in the APK, a fixed JDK, `android.enableR8.fullMode` kept deterministic) [VERIFY with F-Droid's reproducible-builds docs].
3. Open a merge request on `gitlab.com/fdroid/fdroiddata` adding `metadata/io.github.vanowarna.afterlens.yml` (the template is created by an agent task), or file a Request For Packaging issue.
4. JitPack dependencies: F-Droid builds them from source or accepts them if reproducible [VERIFY: may require `srclibs`]. Mitigation: vendor RootEncoder as a git submodule if requested.
5. Respond to reviewer comments; the first inclusion takes days to weeks.

## 4. Google Play (when funded)

1. Create a developer account (an **organization** account if possible, to avoid the personal 12-tester/14-day rule; needs a D-U-N-S number) [VERIFY].
2. Personal account path: recruit **≥ 12 testers** into a closed test for **14 continuous days**, then apply for production access.
3. App content forms:
   - **Privacy policy URL** (doc 07 §8, hosted on GitHub Pages).
   - **Data safety:** "No data collected, no data shared" (true per D-25).
   - **Foreground service declaration:** type `camera` (and `microphone`): description, user impact if interrupted, a **video link** showing the user tapping Start Streaming, and a use case from the list [VERIFY available categories].
   - Content rating questionnaire, target audience (not for children), ads: none.
   - Permissions: `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` justification [VERIFY acceptance].
4. Store listing: 512×512 icon, 1024×500 feature graphic, ≥ 2 phone screenshots, short (80 char) + full description. Never say "spy" or "hidden".
5. Upload the AAB to internal testing → closed → production; use Play App Signing.
6. Automate later: `r0adkll/upload-google-play` or fastlane `supply` with a service account.

## 5. Apple App Store (when funded)

1. Enroll in the Apple Developer Program (individual).
2. In App Store Connect create the app record with bundle ID `io.github.vanowarna.afterlens`.
3. Create an App Store Connect API key → CI secrets; fastlane `match` (certificates in a private repo) or the Xcode cloud-signing alternative [ADR in P14].
4. **TestFlight**: internal (up to 100 team members) and external testers (needs Beta App Review) [VERIFY limits].
5. Privacy "nutrition label": Data Not Collected.
6. Review notes: explain the local-network server, that the app requires the screen on, and that there is no background camera use. Provide a demo video showing VLC on a computer.
7. Licence: Apache-2.0 is compatible with App Store distribution.

## 6. Versioning and update strategy

- `MAJOR.MINOR.PATCH`; RCs are `-rc.N` (GitHub pre-releases only).
- Security fixes → PATCH release within 7 days.
- targetSdk raised every year before Play's deadline (a recurring task in the backlog).
- Support only the latest minor version.

## 7. Beginner release checklist

- [ ] All Phase exit criteria met (doc 16)
- [ ] CHANGELOG reviewed
- [ ] Device checklist (doc 20) passed on ≥ 3 phones
- [ ] Version bumped via the tag only
- [ ] `release/x.y.z` PR → `main` approved and merged
- [ ] Tag pushed, release workflow approved, artifacts downloaded and installed once
- [ ] SHA256SUMS verified locally (`sha256sum -c SHA256SUMS`)
- [ ] `main` merged back into `develop`
- [ ] Announcement (README badge, Discussions post)
