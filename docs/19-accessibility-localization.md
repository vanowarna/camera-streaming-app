# 19 — Accessibility & Localization

| Field | Value |
|---|---|
| Purpose | Accessibility requirements and localization plan (an extra doc a senior team would require) |
| Status | Approved |
| Version | 1.0.0 |

## Decisions

| ID | Decision |
|---|---|
| D-67 | Target WCAG 2.2 AA principles adapted to mobile; TalkBack and VoiceOver fully usable for Start/Stop, URL copy and settings. |
| D-68 | English source strings from P1; translations via **Weblate** hosted (free for libre projects [VERIFY]) from v2. |
| D-69 | RTL layouts supported from P9 (Compose/SwiftUI mirroring); numeric readouts stay LTR. |

## 1. Accessibility requirements

| Area | Requirement | Verified by |
|---|---|---|
| Labels | Every interactive element has a content description incl. state/value | Compose semantics test; manual TalkBack pass |
| Targets | ≥ 48 dp / 44 pt | Android Lint + Accessibility Scanner |
| Contrast | Text ≥ 4.5:1, UI ≥ 3:1 (doc 15 tokens) | Token test with a contrast calculator |
| Colour | Status never by colour alone | Design review |
| Motion | Respect system reduce-motion / animator scale | UI test with animations off |
| Text size | Settings and sheets scale to 200%; HUD degrades gracefully | Manual |
| Haptics | Optional; never the only feedback | Manual |
| Announcements | LIVE start/stop, errors and thermal warnings announced via live regions | TalkBack/VoiceOver pass |

## 2. Localization

- Android: `res/values/strings.xml` with plurals; no string concatenation; placeholders with positional args.
- iOS: String Catalog `Localizable.xcstrings`.
- Units: Mbps, fps, °C/°F (follow the locale), 24 h/12 h time in the OSD per the locale.
- Pseudo-locale (`en-XA`, `ar-XB`) enabled in debug builds for testing truncation and RTL.
- Initial target languages (community-driven): German, Spanish, French, Portuguese (BR), Hindi, Indonesian, Chinese (Simplified), Arabic.
