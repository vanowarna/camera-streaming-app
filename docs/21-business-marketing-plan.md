# 21 — Business & Marketing Plan (how Afterlens earns and grows)

| Field | Value |
|---|---|
| Purpose | How Afterlens is distributed, how it earns money, and how it reaches people, while staying fully open source |
| Status | Approved by the owner (2026-10-13) |
| Version | 1.0.0 |

## Decisions

| ID | Decision |
|---|---|
| D-73 | **Free source, paid convenience.** All code stays Apache-2.0. The full app is free on GitHub Releases and F-Droid. The official Google Play and App Store builds are **paid, one-time purchases**. No features are held back from the free builds. |
| D-74 | Prices: **Google Play USD 4.99 one-time**, **App Store USD 5.99 one-time** (regional pricing via store tiers). No subscriptions, no ads, no in-app purchases in v1. |
| D-75 | **iOS is the main revenue target** after Android v1: iPhone users can't sideload, there is no open-source iOS RTSP-server app, and the closed competitors are small. |
| D-76 | Second revenue line (v2+): a paid **"Afterlens Setup Pack"** (Home Assistant/Frigate configs, multi-camera dashboards, kiosk presets) sold one-time; the core app stays free. |
| D-77 | Marketing = **build in public** from Phase 0 + a coordinated **v1.0 launch** in self-hosting/home-automation communities + permanent **search-traffic guides**. |
| D-78 | The brand (name, icon, official store listings) is the protected asset (doc 14, `TRADEMARK.md`), not the code. |

## 1. Why open source and paid at the same time

- A camera app sees inside people's homes; **open source is the trust argument** against closed competitors (IP Webcam Pro, DroidCam, Spare IPCam).
- Most users never use F-Droid or build from source. They pay a small amount for the **official, signed, auto-updating store build**.
- Precedent: the open-source XMPP client *Conversations* was sold for about €4.99 on Google Play while staying free on F-Droid [VERIFY current status].

## 2. Distribution matrix

| Channel | Price | Who it's for | Phase |
|---|---|---|---|
| GitHub Releases (APK) | Free | Tinkerers, early adopters | P6 pre-release, P10 v1.0 |
| F-Droid | Free | Privacy-focused Android users | P10 |
| Google Play | **USD 4.99 one-time** | Mainstream Android users who want store updates | After funding (Play fee USD 25) |
| Apple App Store | **USD 5.99 one-time** | iPhone/iPad owners (the only practical way to install) | After P14 (Apple fee USD 99/yr) |
| Afterlens Setup Pack | USD 9–15 one-time [decide later] | Home Assistant / Frigate power users | v2 |

### Market price evidence (2026 research)

| Competitor | Model | Price |
|---|---|---|
| IP Webcam Pro (Android) | Paid app | USD 4.99, ~100K installs [VERIFY] |
| DroidCam Pro | One-time or annual unlock | ≈ €4.29 [VERIFY] |
| Spare IPCam (iOS) | Free + Pro unlock | USD 4.99 one-time |
| iRTSP (iOS) | Paid app | USD 0.99 |

## 3. Revenue model (illustrative, not a forecast)

Store commission: 15% under Apple's Small Business Program and Google's first-USD-1M tier [VERIFY].

| Scenario / year | Android sales | iOS sales | Net revenue (≈) |
|---|---|---|---|
| Quiet | 200 | 200 | ≈ USD 1,870 |
| Moderate | 1,000 | 1,000 | ≈ USD 9,330 |
| Strong (a viral launch / featured in a big guide) | 5,000 | 5,000 | ≈ USD 46,700 |

Costs: Apple USD 99/yr, Google USD 25 once, optional domain ≈ USD 15/yr, test devices (second-hand) ≈ USD 150–300 once.

Spending order of the first revenue: 1) Apple fee, 2) Google fee, 3) a used iPhone for testing, 4) a second Android brand, 5) domain.

## 4. Store requirements that affect the plan

| Item | Impact | Plan |
|---|---|---|
| Google Play: new personal accounts need ≥ 12 testers opted in for 14 continuous days before production | Delays launch | Recruit testers from the build-in-public audience during P7–P10; keep a tester list |
| Google Play: paid apps need a payments profile (bank, tax info) | Admin work | Set up when funded |
| Google Play: camera foreground-service declaration with a demo video | Review risk | Record the video during P10 |
| App Store: paid apps need the Paid Apps Agreement + banking + tax forms | Admin work | Set up with the Apple account |
| Licence | Apache-2.0 is fine for paid store distribution | — |
| Third parties can legally rebuild and sell the code | Brand risk | `TRADEMARK.md`; be first and official; fast updates |

## 5. Marketing plan

### 5.1 Build in public (starts now, ongoing)

- After each phase, post the phase report (`docs/reports/phase-N.md`) as a short post with one GIF or video: X, LinkedIn, Mastodon.
- Theme: *"Building a production camera app with AI agents, without mobile experience."* The agent log (`docs/agents/log.md`) is the raw material.
- Goal: 300+ followers and 12+ Play testers before v1.0.

### 5.2 Launch day (v1.0.0, all on one day)

| Channel | Post |
|---|---|
| Hacker News | "Show HN: Afterlens – turn an old phone into a secure, open-source RTSP camera" |
| Reddit r/selfhosted, r/homeassistant | How-to post ("old phone as a Frigate camera in 60 s"), not an ad |
| Home Assistant community forum | "Share your Projects" thread |
| Frigate GitHub Discussions | Guide: using an Android phone as a Frigate camera |
| F-Droid | Listing live |
| AlternativeTo | Listed as an alternative to IP Webcam, DroidCam, Alfred |
| Product Hunt (optional) | Same day or +1 week |

### 5.3 Permanent search traffic

Turn the client recipes (doc 04) into one page each on a GitHub Pages site:

- "Use an old Android phone as a Frigate camera"
- "iPhone as an RTSP camera for Home Assistant"
- "Phone as an OBS webcam without DroidCam"
- "Old phone as a free security camera (no cloud)"

Each page ends with download/store links.

### 5.4 Video

One 60-second demo: phone on a shelf → screen turns off → the feed appears in Home Assistant. Pitch it to homelab and smart-home YouTube creators.

### 5.5 Personal brand

Write a blog/LinkedIn series on the AI-agent development process; submit talks to open-source conferences (e.g. FOSDEM; check call-for-papers deadlines).

## 6. Metrics to watch (no telemetry; public numbers only)

GitHub stars and forks, F-Droid/GitHub release download counts, store sales (store consoles), followers, testers recruited, issues opened by new users.

## 7. Timeline

| When | Business/marketing action |
|---|---|
| P0–P2 (now) | Reserve the name: GitHub org `afterlens`, a domain, social handles. Start build-in-public posts. |
| P6 (MVP) | First public pre-release on GitHub; invite early testers |
| P7–P9 | Grow the tester list to ≥ 12; prepare the store assets and demo video |
| P10 (v1.0) | F-Droid + GitHub launch day (§5.2); pay the Google fee; start the Play closed test |
| v1.0 + 2–4 weeks | Google Play paid launch |
| P11–P14 | iOS build; pay the Apple fee from Android revenue; TestFlight → App Store paid launch |
| v2 | Setup Pack; Weblate translations; localized store listings |
