# Status board

> Update this file in **every** task PR. Keep it current, not historical (history goes in `log.md`).

**Last updated:** 2026-10-13

## Where we are

| Item | Value |
|---|---|
| Current phase | **P2 Streaming core (synthetic)**: PR open into `develop` |
| Roadmap | Approved by the owner on 2026-10-13, who authorized the agent to run P0 → P2 |
| Active task | P2 PR: CI (android-ci + emulator conformance) |
| Next task | After P2 merges: owner runs the P1/P2 exit tests on a phone; P3 (camera) needs the owner's go |
| Last phase tag | — |
| Latest pre-release | — |

## Phase progress

| Phase | State | Tag |
|---|---|---|
| Design (docs 00–21) | ✅ Done | — |
| P0 Repo foundation | ✅ Merged (vanowarna/camera-streaming-app#2); T06 = owner settings, pending | — |
| P1 Android skeleton + CI | ✅ Merged (vanowarna/camera-streaming-app#3); owner exit test pending | — |
| P2 Streaming core (synthetic) | 🔄 PR open | — |
| P3 Live camera → RTSP | ⬜ | — |
| P4 Background streaming | ⬜ | — |
| P5 Connect & security | ⬜ | — |
| P6 MVP hardening (v0.1.0) | ⬜ | — |
| P7–P10 v1.0 | ⬜ | — |
| P11–P14 iOS | ⬜ | — |

## Open PRs

| PR | Branch → base | Tasks | State |
|---|---|---|---|
| (see log) | `phase/p2-streaming-core` → `develop` | P2-T01..T07 | CI running |

## Blockers / waiting on owner

| # | What is needed | Needed by |
|---|---|---|
| B-2 | Android test phone(s): model + Android version (fill in "Owner info" below) | P1 exit test |
| B-3 | GitHub repo settings per P0-T06: rulesets, **Dependency graph + `DEPENDENCY_REVIEW_ENABLED`**, **Code scanning + `CODE_SCANNING_ENABLED`**, default branch `develop`, `release` environment | Recommended now |
| B-4 | Enable GitHub Sponsors on the owner's account (for `.github/FUNDING.yml`) | Optional |
| B-5 | Reserve the name: GitHub org `afterlens`, a domain, social handles (doc 21 §7) | Soon |

## Environment notes for agents

- The cloud container **cannot reach `dl.google.com` or `jitpack.io`** (network policy 403), so Android builds cannot run locally. Build and test through GitHub Actions; read the logs with the GitHub MCP tools. `git clone` from GitHub works (good for reading library sources).
- Local tools that work: `~/go/bin/actionlint`, markdownlint-cli2 (`npm i markdownlint-cli2`), `ffmpeg`/`ffprobe`, JDK 21, Gradle 8.14.3 at `/opt/gradle`.

## Owner info

| Item | Value |
|---|---|
| Test phones | _unknown (ask)_ |
| Review time / week | _unknown (ask)_ |
| Preferred communication | Short summaries with clear "what you need to do" steps |
