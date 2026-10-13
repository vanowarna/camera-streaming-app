# 20 — QA Device Checklist & Support Playbook

| Field | Value |
|---|---|
| Purpose | Manual test checklist for real phones (each phase exit and each release) and how to triage user reports |
| Status | Approved |
| Version | 1.0.0 |

## Decisions

- Every release runs §1 on ≥ 3 phones (different brands); results are pasted into the release PR.
- Support happens in GitHub Discussions/Issues only; no private support channels.

## 1. Device checklist

Device: ______ Model: ______ Android/iOS: ______ App version: ______ Client: VLC/ffmpeg/OBS ______

| # | Check | Pass |
|---|---|---|
| 1 | Fresh install → onboarding → permissions granted | ☐ |
| 2 | Deny camera → blocking state with Settings link → grant → recovers | ☐ |
| 3 | START → VLC plays within 2 s | ☐ |
| 4 | ffprobe shows the expected codec/size/fps | ☐ |
| 5 | Wrong password refused; correct password plays | ☐ |
| 6 | QR scan gives a correct URL (no password by default) | ☐ |
| 7 | Flip camera during the stream → the client continues (or reconnects < 3 s) | ☐ |
| 8 | Screen off 60 min → no gaps > 2 s | ☐ |
| 9 | App swiped from recents → stream continues, notification shown | ☐ |
| 10 | STOP from the notification → stream ends, service gone | ☐ |
| 11 | Wi-Fi off/on → the new URL shown, clients can reconnect | ☐ |
| 12 | Another camera app opened → "Camera in use" → closing it → recovers | ☐ |
| 13 | 4 simultaneous clients → all smooth | ☐ |
| 14 | Thermal simulation (debug menu) T1–T4 → correct behaviour | ☐ |
| 15 | Diagnostics export contains no password (search the zip for it) | ☐ |
| 16 | TalkBack: Start/Stop and copy URL usable | ☐ |
| 17 | (v1) Pro controls visibly change the image; unsupported ones hidden | ☐ |
| 18 | (v1) Snapshot and MJPEG work in a browser / Home Assistant | ☐ |
| 19 | 24 h soak (release only) | ☐ |

## 2. Triage playbook

| Report type | First response | Labels |
|---|---|---|
| Stream stops in the background | Ask for the OEM, Android version, battery settings, diagnostics export; link to the OEM guide | `type:bug`, `area:android`, `needs-device-test` |
| Can't connect | Walk through doc 04 §8 troubleshooting; ask for ffprobe output | `support` |
| Camera control missing | Ask for `capabilities.json` | `area:camera` |
| Security issue posted publicly | Hide/redirect to private reporting, thank the reporter | `security` |
| Feature request | Check the roadmap; label and add to the Projects board | `type:feature` |

Response target: 7 days (volunteer project, stated in `SUPPORT.md`).
