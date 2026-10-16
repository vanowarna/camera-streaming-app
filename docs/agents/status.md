# Status board

> Update this file in **every** task PR. Keep it current, not historical (history goes in `log.md`).

**Last updated:** 2026-10-16

## Where we are

| Item | Value |
|---|---|
| Current phase | **P5 Connect & security** (in review); P4 merged. The owner authorized P3 onward (stop where owner input is needed) |
| Roadmap | Approved by the owner on 2026-10-13; P0 → P2 authorized then, P3 onward on 2026-10-16 (stop where owner input is needed) |
| Active task | P5-T01..T06 on `phase/p5-connect-security` |
| Next task | Green CI → merge P5 → stop: P6 needs owner soak tests (24 h on two phones). Owner: P3–P5 exit tests on the Redmi |
| Last phase tag | — |
| Latest pre-release | — |

## Phase progress

| Phase | State | Tag |
|---|---|---|
| Design (docs 00–21) | ✅ Done | — |
| P0 Repo foundation | ✅ Merged (vanowarna/camera-streaming-app#2); T06 = owner settings, pending | — |
| P1 Android skeleton + CI | ✅ Merged (vanowarna/camera-streaming-app#3); app installs and runs on the owner's phone | — |
| P2 Streaming core (synthetic) | ✅ Merged (vanowarna/camera-streaming-app#4); owner confirmed VLC shows the test pattern on the Redmi (2026-10-16) | — |
| P3 Live camera → RTSP | ✅ Merged (vanowarna/camera-streaming-app#5); emulator camera conformance green; owner exit test pending | — |
| P4 Background streaming | ✅ Merged (vanowarna/camera-streaming-app#6); owner 60-min screen-off test pending | — |
| P5 Connect & security | 🟡 In review (`phase/p5-connect-security`) | — |
| P6 MVP hardening (v0.1.0) | ⬜ | — |
| P7–P10 v1.0 | ⬜ | — |
| P11–P14 iOS | ⬜ | — |

## Open PRs

| PR | Branch → base | Tasks | State |
|---|---|---|---|
| — | — | — | — |

## Blockers / waiting on owner

| # | What is needed | Needed by |
|---|---|---|
| B-3 | GitHub repo settings per P0-T06: rulesets, **Dependency graph + `DEPENDENCY_REVIEW_ENABLED`**, **Code scanning + `CODE_SCANNING_ENABLED`**, default branch `develop`, `release` environment | Recommended now |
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
