# Status board

> Update this file in **every** task PR. Keep it current, not historical (history goes in `log.md`).

**Last updated:** 2026-10-16

## Where we are

| Item | Value |
|---|---|
| Current phase | **P4 Background streaming** (in review); P3 merged. The owner authorized P3 onward (stop where owner input is needed) |
| Roadmap | Approved by the owner on 2026-10-13; P0 → P2 authorized then, P3 onward on 2026-10-16 (stop where owner input is needed) |
| Active task | P4-T01..T05 on `phase/p4-background` |
| Next task | Green CI → merge P4 → P5 (connect & security). Owner: P3 and P4 exit tests on the Redmi |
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
| P4 Background streaming | 🟡 In review (`phase/p4-background`) | — |
| P5 Connect & security | ⬜ | — |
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
