# Afterlens documentation

Design and engineering documents for Afterlens, a free and open-source app that turns a phone into an RTSP/IP camera, CCTV source or webcam.

| # | Document | What it answers |
|---|---|---|
| 00 | [Phase 1 brainstorm](00-phase1-brainstorm.md) | Initial research, options, questions |
| 01 | [PRD](01-prd.md) | What and for whom; scope per release |
| 02 | [Feature specification](02-feature-spec.md) | Exact behaviour + acceptance criteria |
| 03 | [System architecture](03-system-architecture.md) | Components, data flow, threads, state machine |
| 04 | [Streaming & connectivity guide](04-streaming-connectivity-guide.md) | URLs, client recipes, remote access, troubleshooting |
| 05 | [Camera control spec](05-camera-control-spec.md) | Manual controls on Camera2 / AVFoundation |
| 06 | [Performance, thermal & power](06-performance-thermal-power.md) | Profiles, heat, battery, Wi-Fi, latency |
| 07 | [Security & privacy](07-security-privacy.md) | Threat model, auth, privacy policy |
| 08 | [Android design](08-android-design.md) | SDKs, modules, foreground service, OEM handling |
| 09 | [iOS design](09-ios-design.md) | Capture lifecycle, Keep-Awake, Swift RTSP server, limits |
| 10 | [Repo & engineering standards](10-repo-engineering-standards.md) | Branching, commits, linters, agent rules |
| 11 | [Testing & debugging](11-testing-debugging.md) | Test pyramid, conformance suite, diagnostics |
| 12 | [CI/CD spec](12-ci-cd-spec.md) | Workflows, signing, secrets |
| 13 | [Release & store guide](13-release-store-guide.md) | GitHub, F-Droid, Play, App Store |
| 14 | [Open-source governance](14-open-source-governance.md) | Licence, community files, funding |
| 15 | [Design system & UI brief](15-design-system-ui-brief.md) | "Monitor" v2: tokens, type, components, screens |
| 16 | [Roadmap & task backlog](16-roadmap-backlog.md) | **The phased execution plan** |
| 17 | [Risks & decisions](17-risks-decisions.md) | Risk register, decision log, ADR index |
| 18 | [Glossary & primer](18-glossary-primer.md) | Terms and beginner how-tos |
| 19 | [Accessibility & localization](19-accessibility-localization.md) | a11y rules, translations |
| 20 | [QA checklist & support](20-qa-device-checklist.md) | Device tests, triage |
| 21 | [Business & marketing plan](21-business-marketing-plan.md) | Free + paid store builds, pricing, launch plan |

ADRs: [`adr/`](adr/). Agent handbook (rules, status, work log, best practices): [`agents/`](agents/README.md) and the root [`AGENTS.md`](../AGENTS.md).

Tags: `[VERIFY]` marks facts (fees, policies, API details) that must be re-checked before relying on them.
