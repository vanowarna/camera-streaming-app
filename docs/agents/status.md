# Status board

> Update this file in **every** task PR. Keep it current, not historical (history goes in `log.md`).

**Last updated:** 2026-10-13

## Where we are

| Item | Value |
|---|---|
| Current phase | **P1 Android skeleton + CI**: PR open into `develop` (P0 PR waiting to merge) |
| Roadmap | Approved by the owner on 2026-10-13, who authorized the agent to run P0 → P2 |
| Active task | P1 PR: first CI build of the Android project |
| Next task | P2-T01 RTSP-Server spike → ADR-0002 (branch `phase/p2-streaming-core`) |
| Last phase tag | — |
| Latest pre-release | — |

## Phase progress

| Phase | State | Tag |
|---|---|---|
| Design (docs 00–21) | ✅ Done | — |
| P0 Repo foundation | 🔄 PR open (T02 done earlier; T06 = owner settings, pending) | — |
| P1 Android skeleton + CI | 🔄 PR open | — |
| P2 Streaming core (synthetic) | 🔄 Code complete on `phase/p2-streaming-core` (waits for P1 merge) | — |
| P3 Live camera → RTSP | ⬜ | — |
| P4 Background streaming | ⬜ | — |
| P5 Connect & security | ⬜ | — |
| P6 MVP hardening (v0.1.0) | ⬜ | — |
| P7–P10 v1.0 | ⬜ | — |
| P11–P14 iOS | ⬜ | — |

## Open PRs

| PR | Branch → base | Tasks | State |
|---|---|---|---|
| vanowarna/camera-streaming-app#2 | `phase/p0-foundation` → `develop` | P0-T01, T03, T04, T05 + business plan (doc 21) | Green (CodeQL/dependency review gated until the owner enables them) |
| (see log) | `phase/p1-android-skeleton` → `develop` | P1-T01..T06 | CI running |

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
