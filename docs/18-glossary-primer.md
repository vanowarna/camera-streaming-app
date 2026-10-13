# 18 — Glossary & Beginner Primer

| Field | Value |
|---|---|
| Purpose | Plain-language explanations of every tool and term you will meet, plus how-tos you'll need |
| Status | Approved; extend whenever a new term appears |
| Version | 1.0.0 |

## Decisions

- Written for a reader with no mobile experience. Every how-to is copy-paste friendly.

## 1. Glossary

| Term | Meaning |
|---|---|
| **AAB** | Android App Bundle. The upload format for Google Play; Play generates device-specific APKs from it. |
| **ADB** | Android Debug Bridge. A command-line tool to install apps, read logs and forward ports to a phone over USB/Wi-Fi. |
| **ADR** | Architecture Decision Record. A short document explaining one important decision. |
| **AGP** | Android Gradle Plugin: teaches Gradle how to build Android apps. |
| **API level / SDK** | A number per Android version (Android 15 = 35, 16 = 36). `minSdk` = oldest supported; `targetSdk` = the version whose rules the app follows. |
| **APK** | The Android app file you can install directly. |
| **AVFoundation** | Apple's framework for camera and media. |
| **Bitrate** | How much data per second the video uses (Mbps). Higher = better quality and more bandwidth. |
| **Camera2** | Android's low-level camera API; needed for manual controls. |
| **CI/CD** | Continuous Integration/Delivery: GitHub Actions builds and tests every change and produces downloadable files. |
| **Codec (H.264/H.265)** | Video compression formats. H.264 = most compatible; H.265 (HEVC) = smaller but less supported. |
| **Compose / SwiftUI** | Modern UI toolkits for Android / iOS. |
| **DCO** | Developer Certificate of Origin: by adding `Signed-off-by:` to a commit, you certify you have the right to contribute it (`git commit -s`). |
| **Digest auth** | A login method where the password is never sent in plain text. |
| **F-Droid** | A free, open-source Android app store that builds apps from source. |
| **fastlane** | A tool that automates store uploads and signing. |
| **ffmpeg / ffprobe / ffplay** | Swiss-army-knife video tools; we use them to test streams. |
| **Foreground service (FGS)** | An Android component that keeps running with a visible notification, e.g. while the screen is off. |
| **fps** | Frames per second. |
| **Gradle** | The Android build system; `./gradlew <task>` runs it. |
| **Hilt** | A library that wires app components together (dependency injection). |
| **IDR / keyframe** | A complete video frame from which decoding can start. |
| **ISP** | The phone's image signal processor that turns sensor data into a picture. |
| **JitPack** | A service that builds libraries from GitHub; RootEncoder is published there. |
| **MediaCodec / VideoToolbox** | Android / iOS access to the hardware video encoder. |
| **mDNS / Bonjour** | Lets devices find each other by name on a LAN (`name.local`). |
| **MJPEG** | Video as a sequence of JPEG images; works in browsers, uses a lot of bandwidth. |
| **NVR** | Network Video Recorder (Frigate, Blue Iris…). |
| **ONVIF** | A standard for IP cameras to be discovered and controlled by NVRs. |
| **RTP / RTSP** | RTSP is the "remote control" protocol (play/stop); RTP carries the actual video packets. |
| **SBOM** | Software Bill of Materials: a list of everything included in a build. |
| **SDP** | A text description of the stream (codec etc.) sent by RTSP DESCRIBE. |
| **Signing key / keystore** | A cryptographic key proving that updates come from you. Lose it and users can't update. |
| **SemVer** | Version numbers MAJOR.MINOR.PATCH. |
| **TestFlight** | Apple's beta-testing app distribution. |
| **Xcode / XcodeGen** | Apple's IDE/build tools (macOS only); XcodeGen creates the Xcode project from a simple YAML file. |

## 2. How-to: download and install a CI build on your Android phone

1. On GitHub, open **Actions** → choose the **android-ci** workflow → click the latest green run on `develop`.
2. Scroll to **Artifacts** → download `afterlens-debug-apk` (a zip). You must be logged in.
3. Unzip it; you get `app-debug.apk`.
4. Move it to the phone (USB, Google Drive, email to yourself), or download it directly on the phone from GitHub in the browser.
5. Tap the APK. Android asks to allow "Install unknown apps" for that app (Files/Chrome) → allow → Install.
6. Debug builds are named "Afterlens Debug" and can sit next to a release version.

## 3. How-to: enable Developer options and USB debugging (optional, for logs)

1. Settings → About phone → tap **Build number** 7 times.
2. Settings → System → Developer options → enable **USB debugging**.
3. On the computer install "Android SDK Platform-Tools" (from developer.android.com) and run `adb devices` → accept the prompt on the phone.
4. Logs: `adb logcat -s Afterlens:*`.

## 4. How-to: test a stream from your computer

1. Install VLC (videolan.org) and/or ffmpeg.
2. Phone and computer on the same Wi-Fi.
3. Copy the URL from the app's Connect sheet.
4. VLC → Media → Open Network Stream → paste.
5. Command line: `ffprobe -rtsp_transport tcp "rtsp://cam:PASS@<ip>:8554/live"`.

## 5. How-to: review and merge a PR (owner)

1. Open the PR → **Files changed** to skim; **Checks** must all be green.
2. Read "How to test" in the PR description; test on your phone if asked.
3. Click **Squash and merge** (the title must follow Conventional Commits).
4. Click **Delete branch**.

## 6. How-to: create the Android signing key (Phase 10, once)

Follow doc 12 §4. Store the `.jks` file and passwords in your password manager and on an offline USB stick. **Never commit it.**

## 7. Why things are done this way (short)

- **Why a foreground service?** Android stops background apps to save battery; a visible notification is the official way to keep the camera running.
- **Why no auto-start at boot?** Android 15 forbids starting the camera from the background after boot, for privacy.
- **Why the iPhone screen stays on:** iOS turns off the camera for apps that are not on screen.
- **Why a VPN for remote access:** RTSP video is not encrypted; a VPN encrypts it and avoids exposing the phone to the internet.
