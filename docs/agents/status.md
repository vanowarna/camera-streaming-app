# Status board

> Update this file in **every** task PR. Keep it current, not historical (history goes in `log.md`).

**Last updated:** 2026-11-06

## Where we are

| Item | Value |
|---|---|
| Current phase | **P8 Extra outputs** (in progress); P7 merged and tested by the owner on the Redmi |
| Roadmap | Approved by the owner on 2026-10-13; P0 → P2 authorized then, P3 onward on 2026-10-16 (stop where owner input is needed) |
| Active task | P8 on `phase/p8-extra-outputs`: HTTP snapshot/MJPEG, mDNS, viewers list, lockout, OSD (three parallel agents) |
| Next task | Merge the P8 slices → green CI → merge P8 → owner tests P8; then P9 (final UI). Still open: owner 24 h soak → tag `v0.1.0` |
| Last phase tag | — |
| Latest pre-release | `dev-latest` (Development build, updated on every `develop` merge) |

## Phase progress

| Phase | State | Tag |
|---|---|---|
| Design (docs 00–21) | ✅ Done | — |
| P0 Repo foundation | ✅ Merged (vanowarna/camera-streaming-app#2); T06 = owner settings, pending | — |
| P1 Android skeleton + CI | ✅ Merged (vanowarna/camera-streaming-app#3); app installs and runs on the owner's phone | — |
| P2 Streaming core (synthetic) | ✅ Merged (vanowarna/camera-streaming-app#4); owner confirmed VLC shows the test pattern on the Redmi (2026-10-16) | — |
| P3 Live camera → RTSP | ✅ Merged (vanowarna/camera-streaming-app#5); emulator camera conformance green; owner exit test pending | — |
| P4 Background streaming | ✅ Merged (vanowarna/camera-streaming-app#6); owner 60-min screen-off test pending | — |
| P5 Connect & security | ✅ Merged (vanowarna/camera-streaming-app#7); owner: works on the Redmi | — |
| P6 MVP hardening (v0.1.0) | ✅ Merged (vanowarna/camera-streaming-app#8, orientation fix vanowarna/camera-streaming-app#9); owner 24 h soak pending | — |
| P7 Pro controls + H.265 + audio | ✅ Merged (vanowarna/camera-streaming-app#10); owner: everything works (2026-11-06) | — |
| P8 Extra outputs | 🔵 In progress (`phase/p8-extra-outputs`) | — |
| P9–P10 v1.0 | ⬜ | — |
| P11–P14 iOS | ⬜ | — |

## Open PRs

| PR | Branch → base | Tasks | State |
|---|---|---|---|
| — | — | — | — |

## Blockers / waiting on owner

| # | What is needed | Needed by |
|---|---|---|
| B-3 | (Paused by the owner on 2026-10-17) GitHub repo settings per P0-T06: rulesets, **Dependency graph + `DEPENDENCY_REVIEW_ENABLED`**, **Code scanning + `CODE_SCANNING_ENABLED`**, default branch `develop`, `release` environment | Recommended now |
| B-4 | Enable GitHub Sponsors on the owner's account (for `.github/FUNDING.yml`) | Optional |
| B-5 | Reserve the name: GitHub org `afterlens`, a domain, social handles (doc 21 §7) | Soon |

## Environment notes for agents

- The cloud container **cannot reach `dl.google.com` or `jitpack.io`** (network policy 403), so Android builds cannot run locally. Build and test through GitHub Actions; read the logs with the GitHub MCP tools. `git clone` from GitHub works (good for reading library sources).
- Local tools that work: `~/go/bin/actionlint`, markdownlint-cli2 (`npm i markdownlint-cli2`), `ffmpeg`/`ffprobe`, JDK 21, Gradle 8.14.3 at `/opt/gradle`.

## Owner info

| Item | Value |
|---|---|
| Test phones | Redmi Note 11 Pro, Android 13 (MIUI). Expect MIUI battery/autostart limits in P4 |
| Review time / week | _unknown (ask)_ |
| Preferred communication | Short summaries with clear "what you need to do" steps |
