# 07 — Security & Privacy

| Field | Value |
|---|---|
| Purpose | Threat model, secure defaults, auth/TLS design, data handling, permissions, privacy policy draft, vulnerability disclosure |
| Status | Approved |
| Version | 1.0.0 |

## Decisions

| ID | Decision |
|---|---|
| D-24 | **Secure by default:** auth on, random credentials, listen on LAN interfaces only, never cellular, VPN interfaces opt-in. |
| D-25 | **No telemetry, no analytics, no ads, no Google Play services, no network calls except serving streams.** |
| D-26 | **No stealth features ever:** a visible notification, an in-app LIVE indicator, no hiding of the launcher icon, no "fake screen-off". |
| D-27 | Crash/diagnostic data stays on the device and is shared only by the user through the share sheet. |
| D-28 | Vulnerabilities are reported via GitHub Private Vulnerability Reporting; 90-day disclosure. |

## 1. Assets

| Asset | Why it matters |
|---|---|
| Live video/audio | Privacy of people in view; the most sensitive asset |
| Stream credentials | Grant access to the video |
| Device integrity | The app must not become a pivot into the phone |
| Project supply chain | Malicious releases would reach all users |

## 2. Threat model (STRIDE summary)

| # | Threat | Actor | Mitigation | Release |
|---|---|---|---|---|
| T1 | Unauthenticated viewing | LAN user, IoT malware | Auth on by default, random password, rate limit + lockout | MVP / v1 |
| T2 | Password sniffing | LAN eavesdropper | Digest (no cleartext password); Basic disabled by default | MVP |
| T3 | Video sniffing | LAN eavesdropper, open Wi-Fi | Document VPN; RTSPS in v2; warn when on an open Wi-Fi network (no WPA) | MVP docs / v1 warning |
| T4 | Malformed RTSP/HTTP input → crash or RCE | Any client | Memory-safe languages (Kotlin/Swift), strict parsers with size limits (header ≤ 8 KB, ≤ 32 headers, request line ≤ 2 KB), fuzzing in CI | MVP |
| T5 | Resource exhaustion (DoS) | Any client | Max clients, max pending connections 8, idle timeout 30 s before PLAY, RTSP session timeout 60 s | MVP |
| T6 | Internet exposure | Port-forwarding user | No UPnP; docs warning; bind only to private/VPN interfaces | MVP |
| T7 | Stalkerware misuse | Abusive partner | D-26; the OS camera privacy indicator remains; the notification can't be hidden | MVP |
| T8 | Malicious dependency / CI compromise | Supply-chain attacker | Pinned action SHAs, Dependabot/Renovate, dependency review, CodeQL, SBOM, Gradle dependency verification metadata, signed releases + build provenance | Phase 0/10 |
| T9 | Signing-key theft | Attacker with repo access | Key only in GitHub encrypted secrets + offline backups; protected `release` environment needing manual approval | Phase 10 |
| T10 | Credentials leak via QR/screenshots | Shoulder surfing | QR without credentials by default; password hidden by default; `FLAG_SECURE` on the credentials view (screenshots blocked) | MVP |
| T11 | Credentials in logs/diagnostics | Support flow | Logger redaction filter; export strips secrets; a unit test asserts it | MVP |

## 3. Authentication design

- **RTSP:** Digest (RFC 2617; MD5, `qop=auth`, server nonce rotated every 5 minutes, bound to the client IP). Some clients fail with `qop`; fall back to no-qop Digest for compatibility [VERIFY with Blue Iris/ZoneMinder]. The stream path is never treated as a secret.
- **HTTP (v1):** the same Digest; Basic only with "legacy clients" on.
- **Password generation:** 12 characters from `[A-Za-z0-9]` using `SecureRandom` (≈ 71 bits of entropy).
- **Storage:** an AES-GCM key in the Android Keystore encrypts the password in DataStore. iOS: Keychain, `kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly`.
- **Lockout:** a per-IP sliding window of 10 failures/60 s → 5-minute block (v1). Logged without the password.

## 4. TLS (v2 plan)

RTSPS on 8555: a self-signed ECDSA P-256 cert generated on the device, with its SHA-256 fingerprint shown in the Connect sheet/QR for pinning. Optional user-provided cert (PKCS#12 import). An ADR will be needed for client compatibility testing (ffmpeg supports `rtsps`; VLC partially [VERIFY]).

## 5. Network exposure rules

| Interface type | Default |
|---|---|
| Wi-Fi STA, hotspot (AP), USB/Bluetooth tether, Ethernet | Bind ✅ |
| VPN (`tun*`, Tailscale) | Off; opt-in toggle |
| Cellular (`rmnet*`, `ccmni*`, etc.) | Never ❌ |
| IPv6 | v1: link-local + ULA only; global IPv6 off by default (global v6 is often reachable from the internet) |

Implementation: bind sockets to specific interface addresses (not `0.0.0.0`) and recheck on `ConnectivityManager` network callbacks.

## 6. Permissions rationale

| Permission | Why | When requested |
|---|---|---|
| `CAMERA` | Capture video | Onboarding |
| `RECORD_AUDIO` | Optional audio | When the user enables audio |
| `POST_NOTIFICATIONS` (33+) | Show the live notification + Stop | Onboarding |
| `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_CAMERA`, `FOREGROUND_SERVICE_MICROPHONE` (34+) | Stream with the screen off | Install-time |
| `INTERNET`, `ACCESS_NETWORK_STATE`, `ACCESS_WIFI_STATE` | Serve streams, list IPs | Install-time |
| `WAKE_LOCK` | Keep CPU/Wi-Fi awake | Install-time |
| `CHANGE_WIFI_MULTICAST_STATE` | mDNS (v1) | Install-time |
| `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` | Opens the exemption dialog. Allowed by Play for apps whose core function is broken by Doze [VERIFY Play policy acceptance]; the F-Droid build uses it freely. | Onboarding |
| `RECEIVE_BOOT_COMPLETED` | "Tap to resume" notification after reboot | Install-time |

Explicitly **not** requested: location, storage, contacts, phone, `SYSTEM_ALERT_WINDOW`.

> Note: listing Wi-Fi SSID requires location on Android; we deliberately **don't show the SSID** to avoid the location permission.

## 7. Data handling

| Data | Stored | Leaves device? |
|---|---|---|
| Video/audio | Never stored (v1) | Only to authenticated clients on the LAN/VPN |
| Settings, credentials | App-private storage, encrypted secret | Never (excluded from Android auto-backup: `android:dataExtractionRules`) |
| Logs | RAM ring buffer + rotating file ≤ 2 MB | Only via a user-initiated export |
| Crash info | Local file | Only via a user-initiated export |

## 8. Privacy policy (draft, to be hosted in the repo and linked in the stores)

> **Afterlens Privacy Policy** — effective <date>
> Afterlens does not collect, transmit, sell or share any personal data with the developers or any third party. The app has no analytics, advertising or tracking. Camera and microphone data are sent only to devices on your network (or VPN) that you connect with the credentials shown in the app, and are not recorded by the app. Logs and crash information stay on your device unless you choose to export and share them. Settings are stored only on your device. You are responsible for complying with local laws on video and audio surveillance. Contact: via GitHub issues or the security policy.

## 9. Legal and ethical notices (in-app, Settings → About → Legal)

- Inform people who are being filmed; follow local CCTV law (e.g. GDPR household exemption limits when filming public space).
- Audio recording may require consent from all parties in some jurisdictions.
- Not designed for life-safety or certified security use.

## 10. Vulnerability disclosure

`SECURITY.md`: report via GitHub → Security → "Report a vulnerability" (private). Acknowledge within 7 days, fix target 30 days for high severity, coordinated disclosure ≤ 90 days. Only the latest minor release is supported.

## 11. Security review checklist (Phase 10 gate)

- [ ] Fuzzing ran ≥ 1 hour per parser without crashes
- [ ] No secrets in logs (automated test)
- [ ] Auth cannot be bypassed via different paths/methods (`OPTIONS`, `GET_PARAMETER`, path tricks such as `/live/../`)
- [ ] Cellular binding is impossible (unit test of the interface filter)
- [ ] Manifest: `exported` components reviewed, `allowBackup` rules set, no cleartext rules beyond the local server
- [ ] Release signing via the protected environment only
- [ ] CodeQL + dependency review clean
