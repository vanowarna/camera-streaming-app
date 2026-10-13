# 14 — Open-Source Governance

| Field | Value |
|---|---|
| Purpose | Licence, community files, decision making, roadmap publication, funding, trademark, third-party notices |
| Status | Approved |
| Version | 1.0.0 |

## Decisions

| ID | Decision |
|---|---|
| D-58 | **Licence: Apache-2.0** for all code and docs. The `NOTICE` file lists the copyright and third-party attributions. |
| D-59 | **DCO 1.1** sign-off; no CLA. |
| D-60 | Governance model: **BDFL** (owner) until there are ≥ 3 regular maintainers; then a lightweight maintainer council (documented in `GOVERNANCE.md`). |
| D-61 | Code of Conduct: **Contributor Covenant 2.1**. |
| D-62 | Funding: **paid official store builds** (doc 21) as the main income, plus GitHub Sponsors for donations; Open Collective later if expenses need transparent accounting. |

## 1. Why Apache-2.0

- Same licence as the core dependencies (RootEncoder, RTSP-Server, AndroidX, ZXing), so there are no compatibility questions.
- An explicit patent grant (relevant around video codecs and protocols).
- Compatible with App Store distribution (GPL is not, practically).
- Trade-off accepted: closed forks are possible. The brand (name/icon) is protected through the trademark policy, not the licence.

Codec note: we use the phone's built-in hardware encoders (the OEM pays the H.264/HEVC patent licences for the device) and ship no codec implementation. This is not legal advice.

## 2. Community files (created in Phase 0)

| File | Content |
|---|---|
| `README.md` | What/why, screenshots, quick start (install APK, open VLC), client recipes link, status badges, roadmap link, sponsor link |
| `LICENSE` | Apache-2.0 full text |
| `NOTICE` | "Afterlens, Copyright 2026 the Afterlens contributors" + third-party notices |
| `CONTRIBUTING.md` | Dev setup, branch workflow (doc 10), DCO, how to pick an issue, PR checklist, AI-assisted contributions policy (allowed; the contributor is responsible, must review and test) |
| `CODE_OF_CONDUCT.md` | Contributor Covenant 2.1, contact via a private GitHub method |
| `SECURITY.md` | Doc 07 §10 |
| `GOVERNANCE.md` | D-60 |
| `SUPPORT.md` | Where to ask (Discussions), what to include (diagnostics export) |
| `.github/ISSUE_TEMPLATE/` | `bug_report.yml` (device, Android version, app version, client app, steps, diagnostics), `feature_request.yml`, `device_report.yml` (capabilities.json), `config.yml` (security link → private reporting) |
| `TRADEMARK.md` | Forks must rename and change the icon; "Compatible with Afterlens" is fine |

## 3. Roadmap publication

GitHub Projects board "Afterlens Roadmap" with columns Backlog / Next / In progress / Done, fed from doc 16 task IDs (one issue per task with the label `phase:N`). Milestones per phase.

Labels: `type:bug`, `type:feature`, `type:docs`, `area:android`, `area:ios`, `area:server`, `area:camera`, `good first issue`, `help wanted`, `security`, `needs-device-test`.

## 4. Funding

- GitHub Sponsors tiers: Supporter (USD 3), Device fund (USD 10), Sponsor (USD 50, logo in README).
- Spending priorities, published transparently: 1) Apple Developer fee, 2) Google Play fee, 3) test devices (a used Samsung, a Xiaomi, an iPhone), 4) domain (optional).
- `FUNDING.yml` in `.github/`.

## 5. Name and trademark

- Name history: "LensCast" (rejected: overlaps with Google Lens / Google Cast) → "TallyCam" (rejected: the name already exists) → **Afterlens** (2026-10-13). Web searches for Afterlens found no app, GitHub project or brand; the nearest names are unrelated photo editors (AfterFocus, Afterlight).
- **Before v1.0:** search USPTO, EUIPO eSearch, the WIPO Global Brand Database, Google Play, the App Store and F-Droid [VERIFY]. Also register the GitHub organization or handle and a domain if available.
- Brand story for marketing: *"Your old phone's lens has an afterlife."*
- Registration is optional (costly); use ™ informally.

## 6. Third-party notices

Use **AboutLibraries** (Apache-2.0, works offline) to generate the in-app licence screen and a `third_party_notices.md` [ADR in Phase 9]. Google's `oss-licenses-plugin` is rejected because it depends on Play services (conflicts with D-34).

## 7. Release of AI-generated code

All code merged has been reviewed by a human maintainer, CI-tested and signed off (DCO). The `Co-Authored-By` trailers for AI tools are allowed and kept.
