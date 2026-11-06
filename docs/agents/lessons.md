# Lessons learned

Gotchas that cost time, with the fix. Add an entry whenever something surprises you or takes more than ~15 minutes. Newest at the bottom.

Template:

```markdown
## L-NNN <short title> (YYYY-MM-DD, task ID)
- **Symptom:** what you saw (error text)
- **Cause:** why
- **Fix:** what worked
- **Prevent:** rule/check to avoid it next time
```

---

## L-001 No maintained open-source iOS RTSP *server* exists (2026-10-13, Phase 1)

- **Symptom:** Searching for an iOS equivalent of RTSP-Server found only publishers (HaishinKit: RTMP/SRT/WHIP; RootEncoder-iOS: an unstable client) or closed-source apps.
- **Cause:** Niche need; App Store apps keep their servers closed.
- **Fix:** Plan our own Swift RTSP/RTP server (doc 09 §4, P12).
- **Prevent:** Don't spend time re-searching; check this entry first.

## L-002 Search results disagree on library versions (2026-10-13, Phase 1)

- **Symptom:** mvnrepository showed RootEncoder 2.4.5; the GitHub README shows 2.8.1.
- **Cause:** RootEncoder is published on JitPack; mvnrepository's index is stale.
- **Fix:** Trust the project README / JitPack / GitHub releases.
- **Prevent:** Verify dependency versions at the source (GitHub releases or JitPack), not aggregators.

## L-003 Camera foreground services and boot (2026-10-13, design)

- **Symptom:** "Auto-start streaming at boot" looks easy but isn't allowed.
- **Cause:** Android 12+ background FGS start limits; Android 15 forbids starting camera-type FGS from `BOOT_COMPLETED` [VERIFY exact rule in P4].
- **Fix:** A "Tap to resume" notification after boot (F-22).
- **Prevent:** Start camera FGS only from a visible Activity or a user action.

## L-004 Name checks need more than one search (2026-10-13, naming)

- **Symptom:** "TallyCam" passed a quick web search but the owner found it already exists.
- **Cause:** A single general web search misses store listings and small products.
- **Fix:** Renamed to Afterlens after several searches (apps, GitHub, brand).
- **Prevent:** For any name, search the Play Store, App Store, F-Droid, GitHub, USPTO/EUIPO and the domain before adopting it; record the evidence in doc 14.

## L-005 Never `git stash -u` with build outputs around (2026-10-13, P0/P1)

- **Symptom:** After `git stash -u` and a branch switch, a commit accidentally contained 400 files of `build/` output and landed on the wrong branch.
- **Cause:** The new `android/.gitignore` was itself untracked, so `build/` folders were not ignored; the switch failed halfway and the chained commands kept running.
- **Fix:** Reset the unpushed local commit, cleaned `android/`, redid the change on the right branch.
- **Prevent:** To change another branch, use `git worktree add ../wt-p0 phase/p0-...` instead of stash+switch. Never chain `git switch ... && edit && commit` without checking the current branch.

## L-006 Building Android in a sandbox without Google Maven (2026-10-13, P1)

- **Symptom:** `dl.google.com` and `jitpack.io` return 403 through the sandbox proxy; the Android SDK and AGP can't be downloaded. `git clone` from GitHub, Maven Central and the Gradle Plugin Portal work.
- **Fix:** Pure-Kotlin modules + Spotless run locally with `tools/dev/local-check.sh` (local Gradle 8.14 at `/opt/gradle`). Android modules are built by GitHub Actions; read failures with the GitHub MCP job-log tool.
- **Prevent:** Put logic in pure JVM modules where possible. Copy known-good versions from projects that build in CI (clone RootEncoder / Now in Android and read their `libs.versions.toml`).

## L-007 Maven Central rate limits (2026-10-13, P1)

- **Symptom:** Random `Could not resolve ...` errors (HTTP 429) from Maven Central in the sandbox.
- **Fix/Prevent:** Retry; `local-check.sh` retries automatically.

## L-008 GitHub security features must be enabled before their CI checks work (2026-10-13, P0)

- **Symptom:** `dependency-review` failed with "Dependency graph is not enabled"; CodeQL failed with "Code scanning is not enabled".
- **Fix:** Both jobs run only when the repository variables `DEPENDENCY_REVIEW_ENABLED` / `CODE_SCANNING_ENABLED` are `true`. The owner enables the features (P0-T06) and sets the variables.
- **Prevent:** New CI jobs that depend on repository features must be gated the same way and documented in P0-T06.

## L-009 `advanceUntilIdle()` ignores `backgroundScope` work (2026-10-13, P2)

- **Symptom:** All `StreamController` tests stayed in `Idle`; the worker coroutine never ran.
- **Cause:** The controller's worker loop runs in `backgroundScope` (it never ends). In kotlinx-coroutines-test, `advanceUntilIdle()` stops when only background work is left.
- **Fix:** Use `runCurrent()` after each action (the controller has no delays).
- **Prevent:** For never-ending loops in tests: `backgroundScope` + `runCurrent()`/`advanceTimeBy()`.

## L-010 Testing RTSP tooling locally (2026-10-13, P2)

- `ffmpeg` is installed. A full RTSP server (MediaMTX) can be built from the Go proxy: copy the module from `~/go/pkg/mod/github.com/bluenviron/mediamtx@v1.15.3`, add `internal/core/VERSION` and an empty `internal/servers/hls/hls.min.js`, then `go build`. Publish a test stream with `ffmpeg -re -f lavfi -i testsrc=size=1280x720:rate=15 -c:v libx264 -f rtsp rtsp://127.0.0.1:18554/live`, then run `tools/conformance/check-stream.sh` against it.

## L-011 Libraries can force a higher compileSdk (2026-10-13, P2)

- **Symptom:** CI `checkDebugAarMetadata` failed: "Dependency 'com.github.pedroSG94:RTSP-Server:1.4.3' requires … compile against version 37".
- **Cause:** The library's AAR metadata sets a minimum compileSdk. Our local checks can't see this (no Android build locally).
- **Fix:** compileSdk 37 in all Android modules; targetSdk stays 36 (independent setting).
- **Prevent:** When adding an Android library, check its `compileSdk` in its build file (we can `git clone` it) before pushing.

## L-012 GitHub runner disk too small for the default emulator (2026-10-13, P2)

- **Symptom:** android-conformance timed out with `adb: device 'emulator-5554' not found`. Earlier in the log: `FATAL | Not enough space to create userdata partition. Available: 6649 MB, need 7372 MB`.
- **Cause:** `ubuntu-24.04` runners have little free disk after Gradle caches + system image.
- **Fix:** Delete unused preinstalled toolchains (.NET, GHC, Swift, Boost, NDK) and set `disk-size: 4096M` on the emulator runner.
- **Prevent:** When an emulator "never boots", search the log for `FATAL` around "Launch Emulator" first. The boot-poll lines hide it (filter them out).

## L-013 Clean up APKs between emulator test steps (2026-10-13, P2)

- **Symptom:** After the RTSP smoke test passed, `connectedDebugAndroidTest` failed with `INSTALL_FAILED_UPDATE_INCOMPATIBLE: signatures do not match`.
- **Cause:** The smoke test left the debug APK installed; Gradle's test run installs a build signed with a different debug key.
- **Fix:** `emulator-smoke.sh` uninstalls the app when it finishes.

## L-014 Measure stream gaps by arrival time, not stream timestamps (2026-10-16, P4)

- **Symptom:** The first `gap-check.sh` reported PASS on a stream that was frozen for 4 s on purpose.
- **Cause:** RTP timestamps come from the sender's frame counter, so a delivery stall leaves no hole in them.
- **Fix:** ffmpeg `-use_wallclock_as_timestamps 1` stamps frames on arrival; the stall now shows as a 4.1 s gap.
- **Prevent:** Test every checker with an injected fault (here: `kill -STOP` on a local publisher) before trusting a PASS.

## L-015 The emulated camera is slow (2026-10-16, P3)

- **Symptom:** The emulator camera stream passed reachability, codec and resolution, then failed the frame-rate bar (27 frames in 10 s for a 30-frame minimum).
- **Cause:** The emulated camera plus the software encoder deliver about 2–3 fps on GitHub runners.
- **Fix:** In CI the camera check only proves frames flow (1 fps). Real frame rates are checked on phones (doc 20).
- **Prevent:** Set emulator performance bars from a measured CI run, not from phone expectations.

## L-016 Let a fresh emulator settle before camera tests (2026-10-16, P4)

- **Symptom:** The emulator camera stream went live, then the camera was disconnected about 3 s later, two runs in a row; the same step had passed in P3.
- **Cause:** Right after `boot_completed` the emulator is still unlocking the user and starting system services (CameraServiceProxy, Google apps); the camera client got cut off during that window. The longer P4 build shifted the test into it.
- **Fix:** `emulator-smoke.sh` waits for the boot animation to stop plus 20 s before testing; the engine now logs the exact camera error.
- **Prevent:** Before calling an emulator failure a code bug, compare its timestamps with system boot events (`onUnlockedUser`, `onCompletedEventUser`) in the same logcat.

## L-017 "Camera disconnected" was a symptom; read the first error (2026-10-16, P5)

- **Symptom:** Emulator camera streams went live, then the camera was released about 3 s later. L-016 blamed emulator boot activity, and a settle wait happened to make one run pass.
- **Cause:** The RTSP server waited only 5 s for the encoder's first SPS/PPS ("Video info is null"), then failed; stopping the engine released the camera. The emulated camera plus the software encoder can take longer than 5 s to deliver the first frame.
- **Fix:** Our server fork waits up to 20 s. The controller logs the engine error (added in P4), which is what revealed it.
- **Prevent:** Log every failure reason at the place it turns into an error state, and read the earliest app error before blaming the environment. L-016's settle wait stays (it is harmless) but was not the root cause.

## L-018 Two ffprobe traps when measuring live streams (2026-10-17, P6)

- **Symptom:** The first `soak.sh` counted about 7 s of frames per 30 s segment, then about 0.2 %.
- **Cause:** (1) `ffprobe -read_intervals %+N` on a live RTSP stream with `-use_wallclock_as_timestamps` stops early. (2) `-show_entries packet=pts_time -of csv=p=0` can print a trailing comma (`2.064233,`), so a strict number filter drops every line.
- **Fix:** Record with `ffmpeg -t N` (reliable) into a temporary file, then read packet times with `cut -d, -f1`. Validated against a local MediaMTX stream: about 98 % on clean 30 s segments (connect time) and a 6.0 s gap caught on a 6 s stall.
- **Prevent:** Self-test measurement tools against a known stream, clean and with an injected fault, before giving them to the owner (as in L-014). And never `pkill -f` a pattern that also appears in your own command line.

## L-019 Scripted edits must fail loudly (2026-10-17, P6)

- **Symptom:** The P4 change "debug camera intent starts the foreground service" never existed; CI's background step passed anyway because the emulator kept the camera for the test's 15 s.
- **Cause:** That edit used Python `str.replace`, which does nothing when the text does not match; the surrounding code had been reformatted.
- **Fix:** Added the call; CI now asserts `isForeground=true` for `StreamingService` instead of just printing `dumpsys`.
- **Prevent:** Always use an asserting replace helper (`assert old in s`) for scripted edits, and make CI checks assert the property they claim to test, not just log it.
- **Also:** deleting a range "from marker A to marker B" removed an unrelated function in between (`acceptsConnection`, caught by CI). After a range deletion, check `git diff` for removed declarations.

## L-020 Parallel agents cannot compile Android code; the merge is the first build (2026-10-17, P7)

- **Symptom:** P7's first CI run failed in `feature:live`: "No value passed for parameter 'fpsFor'".
- **Cause:** One agent added an optional last parameter (`optionsFor`) to `VideoOptions`; an existing call `VideoOptions(a, b) { ... }` then bound its trailing lambda to the new parameter. Nobody compiled the Android modules before CI (the sandbox cannot, L-006).
- **Fix:** Pass the lambda by name (`fpsFor = { ... }`).
- **Prevent:** When adding a parameter after a function-typed one, grep every call with a trailing lambda. Brief agents about this, and expect the first CI run of a merged multi-agent phase to be the real compile: read its errors first.
