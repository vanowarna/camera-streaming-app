# Security review for v1.0 (Phase 10)

| Field | Value |
|---|---|
| Purpose | The Phase 10 security gate (doc 07 §11): each threat-model item checked against the code |
| Code reviewed | `develop` at `5c2f756` (P9) plus the P10 fixes listed in §3 |
| Date | 2026-11-14 |
| Reviewer | AI agent (Claude Code), for the owner to read and accept |

Legend: ✅ done and backed by code or tests · ⚠️ acceptable for v1.0, with a note or a follow-up ·
❌ missing; must be done or knowingly accepted before the release.

File paths are relative to `android/` unless they start with `docs/`, `tools/` or `.github/`.
Long package paths are shortened: `…/afterlens/` means `src/main/kotlin/io/github/vanowarna/afterlens/`.

## 1. Summary

| Result | Count |
|---|---|
| ✅ | 22 |
| ⚠️ | 9 |
| ❌ | 1 (parser fuzzing) |

Fixed in this review (§3): device-to-device transfer of app data on Android 12+.

Most important open items, in order:

1. **✅ S-1 Global IPv6 (fixed before v1.0, commit 271b353).** The RTSP and HTTP servers listen on every address, including a
   global IPv6 address on Wi-Fi. Doc 07 §5 says global IPv6 is off by default. Most home routers
   block incoming IPv6, and a password is still needed, but this should be closed in v1.0.x.
2. **❌ S-2 No fuzzing.** Doc 07 asks for an hour of fuzzing per parser. Unit tests cover the size
   limits, but no fuzzer exists.
3. **⚠️ S-3 Repo settings (blocker B-3).** CodeQL and dependency review workflows exist, but code
   scanning and the dependency graph are not switched on in the GitHub settings, so their results
   are not enforced.

## 2. Checklist

### 2.1 Authentication (T1, T2)

| # | Check | Result | Evidence |
|---|---|---|---|
| A1 | Every RTSP request except `OPTIONS` needs a login | ✅ | `core/server/…/core/server/rtsp/ServerCommandManager.kt:72-75` calls `checkAccess` for every method but `OPTIONS` (which only lists methods). `DESCRIBE`, `SETUP`, `PLAY`, `GET_PARAMETER`, `TEARDOWN` all pass through it. CI: `tools/conformance/emulator-smoke.sh:89-91` (no password → 401, wrong password → 401, unknown path → 404). |
| A2 | Every HTTP request needs a login, checked before the method and path | ✅ | `core/http/…/core/http/HttpServer.kt:234-245` (`loginAccepted` first, then 405/404). Tests `HttpServerTest.rejectsRequestWithoutCredentials`, `unknownPathIs404AndOtherMethodsAre405`; CI `emulator-smoke.sh:115`. |
| A3 | Auth is on in release builds; "no password" exists only for the debug test pattern | ✅ | `app/…/afterlens/AppContainer.kt:37` always passes the stored credentials (non-null). The test-pattern button exists only when `BuildConfig.DEBUG` (`app/…/afterlens/AfterlensApp.kt:230`). A missing login is logged loudly (`core/server/…/core/server/RtspStreamEngine.kt:137`). |
| A4 | Path tricks (`/live/../`, other paths) don't bypass the login | ✅ | The login is checked before the path (`ServerCommandManager.kt:73-83`). `pathMatches` compares the exact path (`ServerCommandManager.kt:144-148`), so `/live/..` gets 404. HTTP compares exact paths after the login (`HttpServer.kt:240-244`). |
| A5 | Digest is correct (RFC 2617/7616, MD5, `qop=auth` or none) | ✅ | `core/security/…/core/security/DigestAuthenticator.kt:122-143`. Tests `matchesTheRfc2617Example`, `matchesWhatFfmpegSends`, `acceptsQopAuthLikeFfmpeg`. |
| A6 | Basic auth is never accepted | ✅ | `DigestAuthenticator.kt:54` (anything but `Digest` → `MISSING` → 401 challenge). Test `HttpServerTest.rejectsBasicAuth`, `missingOrBasicHeaderAsksForDigest`. |
| A7 | Nonces can't be forged and expire | ✅ | HMAC-SHA256 nonces with a random 32-byte key per server start, 5-minute lifetime (`DigestAuthenticator.kt:37`, `91-115`). Tests `expiredNonceIsStale`, `nonceFromAnotherServerInstanceIsStaleNotOk`. |
| A8 | Comparisons are constant-time | ✅ | `DigestAuthenticator.kt:78-80`, `101`, `176-177` (`MessageDigest.isEqual`). |
| A9 | Digest replay protection | ⚠️ | Nonces are not bound to the client IP and `nc` is not tracked (doc 07 §3 says "bound to the client IP"). Someone who can sniff the LAN can replay a captured RTSP login for up to 5 minutes. The same person can already watch the unencrypted video (T3), so this adds little. HTTP binds the login to the URL (`DigestAuthenticator.kt:61`). Follow-up for v1.1: bind nonces to the client address. |
| A10 | Generated password is strong | ✅ | 16 characters from a 31-letter alphabet with `SecureRandom`, about 79 bits (`core/security/…/core/security/Credentials.kt:13-26`). Better than doc 07's 12 characters/71 bits. Test `generatedPasswordsAreLongUnambiguousAndDifferent`. |
| A11 | Lockout: 10 failures in 60 s → 5-minute block, shared by RTSP and HTTP | ✅ | `core/security/…/core/security/AuthThrottle.kt:14-54`; one throttle for both servers (`RtspStreamEngine.kt:138-145`, `257-259`). Tests in `CredentialsAndThrottleTest`; CI `emulator-smoke.sh:138-151`. |
| A12 | Lockout can't be evicted by many addresses | ⚠️ | At most 256 addresses are tracked; the oldest entry is dropped when full (`AuthThrottle.kt:19`, `37`), even if it is blocked. An attacker with more than 256 LAN addresses could clear a block. Unrealistic on a home LAN; follow-up: never evict blocked entries first. |

### 2.2 Input limits and denial of service (T4, T5)

| # | Check | Result | Evidence |
|---|---|---|---|
| L1 | HTTP head limits: request line ≤ 2 KB, head ≤ 8 KB, ≤ 32 headers | ✅ | `core/http/…/core/http/HttpRequestReader.kt:35-37`. Tests `rejectsLongRequestLine`, `rejectsTooManyHeaders`, `rejectsHeadOver8KiB`; `HttpServerTest.oversizedAndMalformedRequestsAreRefused`. |
| L2 | RTSP request limits | ⚠️ | Line ≤ 4 KB, ≤ 64 header lines, body ≤ 8 KB (`core/security/…/core/security/RtspRequestReader.kt:18-20`). Looser than doc 07 T4 (2 KB line, 32 headers), still bounded; total head at most about 256 KB per request. Tests in `RtspRequestReaderTest`. Accept, or tighten in v1.1. |
| L3 | Slow or idle clients are dropped | ✅ | HTTP: 10 s head timeout plus a reaper (`HttpServer.kt:199`, `208`), test `slowRequestHeadIsDropped`. RTSP: 60 s handshake timeout until `PLAY` (`core/server/…/core/server/rtsp/ServerClient.kt:125`, `283`), then none, because viewers may stay silent (TCP keeps the socket honest). |
| L4 | Client limits | ✅ | RTSP: `maxClients` → 503 (`core/server/…/core/server/rtsp/RtspServer.kt:135-140`). HTTP: `maxClients` → 503 (`HttpServer.kt:191-196`), test `moreViewersThanTheLimitGet503`. Snapshot rate limit 5/s per client, test `snapshotsAreLimitedTo5PerSecondPerClient`. |
| L5 | Memory-safe parsers | ✅ | All parsers are Kotlin. No native code of our own. |
| L6 | Fuzzing ≥ 1 hour per parser | ❌ | **S-2.** No fuzzer in `tools/` or CI. Suggested: a Jazzer (JVM) target for `HttpRequestReader`, `RtspRequestReader` and `DigestAuthenticator.parseParams`, run once for an hour before the release and for a few minutes in CI. This needs a new dev dependency, so an ADR (AGENTS.md H5). |

### 2.3 Network exposure (T6)

| # | Check | Result | Evidence |
|---|---|---|---|
| N1 | No viewers over mobile data or a VPN | ✅ | Every accepted socket is checked by its local interface: `RtspServer.kt:130`, `HttpServer.kt:186` → `RtspStreamEngine.kt:503-507` → `core/stream/…/core/stream/Endpoints.kt:40-44` (cellular prefixes `rmnet`, `ccmni`, `pdp`, `wwan`, `v4-rmnet`, `clat`, `seth`; VPN `tun`, `ppp`, `ipsec`). Tests `EndpointsTest.refusesViewersArrivingOverMobileDataOrVpn`, `HttpServerTest.connectionsFromRefusedInterfacesAreClosed`. |
| N2 | Mobile-data and VPN addresses are never shown | ✅ | `Endpoints.kt:30-32`, used at `RtspStreamEngine.kt:332`, `458`. Tests `shareableDropsLoopbackCellularAndDuplicates`, `vpnAddressesAreNotShared`. |
| N3 | Bind only to private interfaces; global IPv6 off | ✅ | **S-1, fixed before v1.0:** `Endpoints.acceptsConnection` now refuses a connection to a global IPv6 address (`Endpoints.isGlobalIpv6`, unit-tested); link-local and ULA stay allowed. Before: Both servers listen on all addresses (`core/server/…/core/server/rtsp/Sockets.kt:44` `ServerSocket(port)`; `HttpServer.kt:139-142` with `bindAddress = null`) and filter per connection. A connection to the phone's **global IPv6** address on Wi-Fi passes the filter, because the interface is `wlan0`. An interface whose name can't be read is also accepted (`Endpoints.kt:42`). Risk: low (most routers drop inbound IPv6; the password still applies). Fix for v1.0.x: in `acceptsConnection`, refuse IPv6 local addresses that are not link-local or ULA (`fc00::/7`), with a unit test. |
| N4 | No UPnP, no port mapping | ✅ | No UPnP code (searched for `upnp`, `igd`: none). |
| N5 | No internet connections | ✅ | Searched all Kotlin and XML for `http://`, `https://`, `HttpURLConnection`, `OkHttp`, `Retrofit`, `ktor`, `URL(`, `openConnection`, client `Socket(`. Found only: licence headers, the About-screen links (opened in the browser only on tap, `app/src/main/res/values/strings.xml`), a design preview sample, and the local URL builder (`Endpoints.kt:46-66`). Dependencies: RootEncoder (RTSP/RTMP/SRT clients exist in the library but are not used; we only use our RTSP server fork), ZXing, AndroidX. No analytics or Google Play services. |
| N6 | mDNS shows only the camera name, service type, port and path | ✅ | `core/server/…/core/server/MdnsAdvertiser.kt:86-97`, TXT `path` only (`RtspStreamEngine.kt:309`). The name falls back to the phone's device name, which may contain a person's name; the privacy policy says so. |
| N7 | Cleartext RTSP/HTTP | ⚠️ | By design for v1 (doc 07 §4: RTSPS in v2). The password is never sent in clear (Digest only). Video is visible to anyone who can sniff the LAN. Documented in the privacy policy and doc 04. The "open Wi-Fi" warning planned in T3 (v1) is not built: follow-up. |
| N8 | Network security config | ✅ | None is needed. The app makes no outgoing HTTP connections; with targetSdk 36 Android already blocks cleartext for app clients by default, and that rule does not affect our own servers. Recommendation: don't add a config. |

### 2.4 Secrets on the phone (T10, T11)

| # | Check | Result | Evidence |
|---|---|---|---|
| C1 | Password encrypted with a Keystore AES-GCM key | ✅ | `app/…/afterlens/CredentialStore.kt:41-50` (encrypt), `52-68` (decrypt, regenerate if the key is gone), `70-85` (AES-256-GCM, Keystore, key never leaves it). Stored in private `SharedPreferences` (`:24`), not DataStore as doc 07 §3 says; same protection. |
| C2 | Screenshots blocked where the password shows | ✅ | The password appears only in the Connect sheet (searched for `.password`). It opens with `secure = true` (`feature/live/…/feature/live/ConnectSheet.kt:116`) → `SecureFlagPolicy.SecureOn` (`LiveSheet.kt:50`). The password is hidden by default with a fixed-length mask (`ConnectSheet.kt:369-372`). |
| C3 | Sensitive clipboard | ✅ | Password and link-with-password copies set `IS_SENSITIVE` (`ConnectSheet.kt:309`, `402`, `542-555`). The notification "Copy link" (no password) is also marked (`app/…/afterlens/StreamingService.kt:247-255`). The Live-screen link copy (`feature/live/…/LiveLayouts.kt:759-764`) has no password and is not marked: fine. |
| C4 | QR without credentials by default | ✅ | "Include password" toggle, off by default (doc 02 F-06; `ConnectSheet.kt:249`). |
| C5 | No secrets in logs | ✅ | Every message goes through `Redactor` before any sink (`core/common/…/core/common/Logger.kt:38`; patterns at `Redactor.kt:8-20`). Exception text in the ring buffer is redacted (`RingBufferSink.kt:21`). `Credentials.toString()` hides the password (`Credentials.kt:7`). Tests `RedactorTest.loggerNeverPassesSecretsToSinks`, `RingBufferSinkTest.redactsExceptionText`, `logsTheBlockWithoutThePassword`. |
| C6 | No secrets in diagnostics and crash reports | ✅ | The whole report is redacted (`app/…/afterlens/DiagnosticsReport.kt:22`); crash traces too (`CrashReporter.kt:26`). Shared only by the user via the share sheet (`DiagnosticsReport.kt:56-63`). |
| C7 | Logcat gets raw exceptions | ⚠️ | `LogcatSink` passes the original `Throwable` to `android.util.Log` (`app/…/afterlens/AfterlensApplication.kt:31-35`); its message is not redacted. No current code puts a password in an exception message, and other apps can't read our logcat (Android 4.1+). Follow-up: pass a redacted copy, or drop debug-level logcat output in release builds (`Logger.minLevel` is `DEBUG` for all builds, `Logger.kt:22`). |

### 2.5 App components and debug code (manifest)

| # | Check | Result | Evidence |
|---|---|---|---|
| M1 | `exported` set on every component | ✅ | `app/src/main/AndroidManifest.xml`: `MainActivity` exported (launcher, required); `StreamingService` `exported="false"`; `StreamTileService` exported but protected by `android.permission.BIND_QUICK_SETTINGS_TILE` (only System UI can bind). No receivers or providers. |
| M2 | Launcher activity extras from other apps | ✅ | **Fixed before v1.0:** the tile's start extra now carries a random per-process token (`StartRequests.token`); `MainActivity` ignores a start extra without it. Before: `MainActivity` honours `EXTRA_START_STREAM` from **any** caller in release builds (`app/…/afterlens/MainActivity.kt:75-81`). Another app on the phone could open Afterlens and make it go live. Limits: the camera permission must already be granted, Afterlens comes to the front visibly with the LIVE sign and notification, and viewers still need the password. Follow-up: accept the extra only from our own tile (for example a per-install random token in the PendingIntent, checked in the activity). |
| M3 | PendingIntents are immutable and explicit | ✅ | `StreamingService.kt:212-216`, `230-234`; `StreamTileService.kt:72-79`; all `FLAG_IMMUTABLE` with explicit component intents. |
| M4 | Debug-only intents are gated | ✅ | `MainActivity.kt:96` returns early unless `BuildConfig.DEBUG`; that is the only caller of `CredentialStore.setForDebug` and `injectFailure`. Release builds have R8 on (`app/build.gradle.kts`, `isMinifyEnabled = true`). |
| M5 | Debug app can't replace the release app | ✅ | Debug uses the `.debug` application ID and a public debug key (`app/build.gradle.kts`); release signing is separate (P10 signing task). |
| M6 | Backups | ✅ (fixed) | `android:allowBackup="false"` was set, but on Android 12+ that does **not** stop device-to-device transfer. Added `android:dataExtractionRules="@xml/data_extraction_rules"`, which excludes everything from cloud backup and device transfer (§3). |
| M7 | Permissions match doc 07 §6 | ✅ | Manifest lists exactly the doc's permissions minus `ACCESS_WIFI_STATE` and `RECEIVE_BOOT_COMPLETED` (not used). No location, storage, contacts, phone or overlay permissions. |

### 2.6 Abuse (T7)

| # | Check | Result | Evidence |
|---|---|---|---|
| X1 | No stealth: visible notification, LIVE sign, icon can't be hidden | ✅ | Foreground service with an ongoing notification and Stop (`StreamingService.kt:211-238`); no `setComponentEnabledSetting` (launcher hiding) in the code; the OS camera indicator stays on. The dim-while-live screen keeps a LIVE sign (doc 15). |

### 2.7 Supply chain and release (T8, T9)

| # | Check | Result | Evidence |
|---|---|---|---|
| D1 | Dependency licences | ✅ | RootEncoder 2.8.1 (Apache-2.0), RTSP-Server fork (Apache-2.0, in-tree with changes listed), ZXing 3.5.3 (Apache-2.0), AndroidX/Compose and kotlinx-coroutines (Apache-2.0), Geist fonts (OFL-1.1). All listed in `NOTICE` and on the About screen. A generated SBOM comes from the P10 release workflow. |
| D2 | Pinned actions, CodeQL, dependency review | ⚠️ | **S-3.** `.github/workflows/codeql.yml` and `dependency-review.yml` exist with SHA-pinned actions, but the repo settings in blocker B-3 (code scanning, dependency graph, rulesets) are not switched on, so results are not enforced. |
| D3 | JitPack dependency | ⚠️ | RootEncoder comes from JitPack, which builds from GitHub without review. The version is pinned and the repository is limited to `com.github.pedroSG94.*` (`settings.gradle.kts`). Gradle dependency verification metadata (doc 07 T8) is not set up: follow-up. |
| D4 | Release signing only via the protected environment | ⚠️ | Done by the P10 signing/release task (`.github/workflows/release-android.yml`, doc 12), not reviewed here. Needs the `release` environment from B-3. |

## 3. Fixes made in this review

| Fix | Files |
|---|---|
| Exclude all app data from cloud backup **and device-to-device transfer** on Android 12+ (doc 07 §7 asked for this; only `allowBackup="false"` was set) | `app/src/main/AndroidManifest.xml`, `app/src/main/res/xml/data_extraction_rules.xml` |

## 4. Follow-ups (not fixed here)

| ID | What | When |
|---|---|---|
| S-1 | ~~Refuse connections to global IPv6 addresses~~ done; unknown interface names still accepted | Done (v1.0); names: v1.1 |
| S-2 | Parser fuzzing (Jazzer) with an ADR | Before v1.0, or accept the risk in doc 17 |
| S-3 | Turn on the GitHub settings in B-3 | Before the v1.0 tag (owner) |
| S-4 | ~~`EXTRA_START_STREAM` only from our tile (M2)~~ | Done (v1.0) |
| S-5 | Bind Digest nonces to the client IP (A9); keep blocked entries in the throttle (A12) | v1.1 |
| S-6 | Redact or drop raw exceptions in logcat; `INFO` level in release (C7) | v1.1 |
| S-7 | "Open Wi-Fi" warning (T3) and Gradle dependency verification (D3) | v1.1 |
