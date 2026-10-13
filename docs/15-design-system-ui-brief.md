# Afterlens — Design System & UI Brief

| Field | Value |
|---|---|
| Purpose | A self-contained brief to paste into Claude Design (Prompt B). It references no other files. |
| Status | Approved |
| Version | 1.0.0 |

## Decisions

- Dark only. One red accent. Monospaced numerals for all readouts.
- Android uses the Material 3 structure with this theme; iOS uses the HIG structure with the same tokens.
- Red is never the only signal: always pair it with text, an icon or a shape (colour-blind safety).

## 1. Product summary

Afterlens turns a phone into a network camera (RTSP/IP camera, CCTV source, OBS webcam). Free and open source. Users: home-lab/CCTV hobbyists (primary), streamers and creators, makers/developers. Core loop: open → Start → copy the URL or scan the QR → screen off.

## 2. Brand principles

1. **Instrument, not toy.** Inspired by RED/cinema camera HUDs: matte black body, precise white data, one red tally light.
2. **Calm density.** Many numbers, little chrome. Hairlines, not boxes.
3. **Red means live.** Red is reserved for: LIVE/tally state, the active selection, the focus indicator, critical warnings.
4. **Matte and flat.** No gloss, gradients, glassmorphism or drop shadows; elevation by tone only.
5. **Progressive disclosure.** Basic users see Start, URL, QR. Pro controls are one tap away, never in the way.

## 3. Design tokens

### Colour

| Token | Hex | Use |
|---|---|---|
| `bg/base` | `#0B0B0C` | App background, viewfinder letterbox |
| `bg/surface` | `#141416` | Sheets, cards, bars |
| `bg/surface-raised` | `#1C1C1F` | Pressed/selected surface, dialogs |
| `line/hairline` | `#2A2A2E` | 1 px dividers, outlines |
| `line/strong` | `#3A3A40` | Focused outline (non-red) |
| `text/primary` | `#F2F2F2` | Primary text, readouts |
| `text/secondary` | `#A0A0A8` | Labels, units |
| `text/tertiary` | `#6B6B73` | Disabled, hints |
| `accent/red` | `#E10600` | Tally/LIVE, active selection, focus |
| `accent/red-dim` | `#5A0A08` | Red backgrounds (LIVE pill fill), pressed red |
| `status/amber` | `#E8A317` | Warnings (warm, weak signal) |
| `status/green` | `#3DBE6A` | OK / connected (small dots only) |
| `overlay/scrim` | `#000000` at 60% | Behind sheets over the preview |
| `overlay/zebra` | `#F2F2F2` at 70% | Zebra stripes |
| `overlay/peaking` | `#E10600` | Focus peaking (user can switch to white/cyan) |

Contrast: `text/primary` on `bg/base` = 18.4:1; `text/secondary` on `bg/surface` ≥ 7:1; red `#E10600` on `#0B0B0C` ≈ 4.6:1, so red text is used only ≥ 14 sp/pt medium [VERIFY with a checker].

### Typography

| Token | Family | Size / line height | Weight | Use |
|---|---|---|---|---|
| `display` | Inter | 28/34 | 600 | Onboarding titles |
| `title` | Inter | 20/26 | 600 | Sheet titles |
| `body` | Inter | 15/22 | 400 | Body text |
| `label` | Inter | 12/16, +4% tracking, UPPERCASE | 500 | Control labels ("ISO", "SHUTTER") |
| `readout-l` | JetBrains Mono | 20/24, tabular | 500 | Primary values in the Pro panel |
| `readout-s` | JetBrains Mono | 12/16, tabular | 500 | HUD values |
| `caption` | Inter | 11/14 | 400 | Hints |

Fallbacks: Android Roboto / Roboto Mono; iOS SF Pro / SF Mono. Fonts are bundled (both SIL OFL).

### Spacing, radius, elevation, motion

| Token | Value |
|---|---|
| Spacing scale | 2, 4, 8, 12, 16, 24, 32, 48 |
| Screen margin | 16 |
| Radius | `r/0` 0 (HUD), `r/s` 4 (chips, pills), `r/m` 8 (buttons, cards), `r/l` 16 (top of bottom sheets) |
| Hairline | 1 px `line/hairline` |
| Elevation | Tone only: base → surface → surface-raised |
| Motion | `fast` 120 ms, `base` 200 ms, `sheet` 280 ms; easing standard (0.2, 0, 0, 1). LIVE dot pulse 1.6 s. Reduced-motion: no pulse, cross-fades only |
| Touch targets | ≥ 48 dp (Android) / 44 pt (iOS) |

## 4. Component inventory

| Component | Variants / states |
|---|---|
| **Tally pill** | IDLE (grey outline "STANDBY"), LIVE (red fill dim + red dot + "LIVE"), RECONNECTING (amber, animated dots), ERROR (red outline + icon) |
| **Primary action button** | Start (white outline, label "START"), Stop (red fill "STOP"); pressed, disabled, loading |
| **Icon button** | 48 dp, hairline circle; default, pressed, active (red icon), disabled |
| **Chip / segmented control** | Unselected (hairline), selected (white text + red 2 px underline), disabled |
| **Toggle** | Off (grey track), on (white thumb, red track), disabled |
| **Slider** | Hairline track, white thumb, red active segment, value in `readout-l` above, tick marks for stops |
| **Dial (scroll wheel)** | Horizontal tick ruler that scrolls under a fixed red centre index; haptic tick at each stop; long-press for Auto |
| **Readout cell** | Label (UPPERCASE) + value (mono) + unit; states: auto (white), manual (white + small "M"), locked (lock icon), out-of-range (amber) |
| **HUD bar** | Row of readout cells separated by hairlines |
| **Status chip** | Clients, temperature (green/amber/red with an icon), battery, Wi-Fi |
| **URL row** | Protocol tag + monospaced URL (middle-ellipsized) + copy icon button; copied state |
| **QR card** | White QR on `#F2F2F2` quiet zone, caption, "include credentials" toggle |
| **Bottom sheet** | Surface, `r/l` top, drag handle, title, content; half/full heights |
| **List row** | Title, subtitle, trailing value/toggle/chevron; hairline separator |
| **Banner** | Info (hairline), warning (amber left bar), critical (red left bar); dismiss/action |
| **Notification (Android)** | Small mono icon, "LIVE · 2 clients · 1080p25", actions STOP / OPEN |

## 5. Screen inventory

| # | Screen | Purpose | Key data / controls |
|---|---|---|---|
| 1 | Onboarding & permissions | Explain, get camera/notification/(mic) permissions, battery exemption (Android) | 3 steps, progress hairline, rationale text, "Grant" / "Not now" |
| 2 | **Live / Viewfinder** (portrait + landscape) | Primary screen | Full-bleed preview; top HUD: tally pill, clients, fps, bitrate, uptime, battery, temperature; bottom strip: Connect, Flip, START/STOP, Pro, Settings; optional overlays: histogram, zebras, peaking, false colour, level, grid |
| 3 | Stream & connection sheet | Get the URL to clients | Outputs list (RTSP, MJPEG, Snapshot) with toggles; URL rows per IP; QR card; port; username/password (reveal, copy, regenerate) |
| 4 | Pro panel | Camera control | Tabs: VIDEO (resolution, fps, codec, bitrate) · EXPOSURE (EV, ISO, shutter, AE lock, anti-flicker) · FOCUS (AF-C/tap/manual + slider, lock) · COLOUR (WB modes, Kelvin dial, lock) · LENS (0.5×/1×/3× chips, zoom, stabilization). One-hand: dial at the bottom, readouts on top |
| 5 | Connected clients | Who is watching | Rows: IP, protocol/transport, duration, bandwidth; Disconnect |
| 6 | Android screen-off state | Show that it continues | Persistent notification; "Screen will turn off, streaming continues" toast; lock-screen notification view |
| 7 | iOS Keep-Awake | Save power while on | Pure black, tiny dim red dot drifting, "Tap to wake" hint for 3 s |
| 8 | Settings + Diagnostics | Configuration and support | Sections: Security, Network, Quality presets, Behaviour (start on open, keep screen on), Overlays, Language, Diagnostics (live log, export, self-test) |
| 9 | Error & edge states | Clear recovery | No network, camera in use, thermal warning (T1–T4), low battery, permission denied, stream dropped/reconnecting, stopped by system |
| 10 | About / Licences / Support | Trust and funding | Version + commit, licence, third-party notices, privacy policy, Sponsor button (not red) |
| 11 | App icon, splash, notification icon | Brand | Icon: a black rounded square, a minimalist white lens ring, a small red tally dot top-right. Notification: monochrome ring + dot |

### Copy examples

- Start button: "START" / "STOP"
- Empty URL state: "Connect to Wi-Fi to get a stream address."
- Thermal T2: "Phone is hot. Quality reduced to keep streaming."
- Stopped by system: "Android stopped Afterlens in the background. Allow unrestricted battery use to prevent this."

## 6. Platform differences

| Topic | Android (Material 3) | iOS (HIG) |
|---|---|---|
| Navigation | Single activity; bottom sheets (ModalBottomSheet); system back | Sheets with detents (.medium/.large); swipe-down dismiss |
| Settings | Material list items | Inset grouped `List` styled dark |
| Switches | M3 Switch themed | `Toggle` themed |
| Haptics | `HapticFeedbackConstants.CLOCK_TICK` for dial ticks | `UISelectionFeedbackGenerator` |
| Status bar | Edge-to-edge, light icons | Hidden in Live landscape |
| Background state | Notification + screen-off | Keep-Awake mode (screen 7) |
| Fonts fallback | Roboto/Roboto Mono | SF Pro/SF Mono |

## 7. Accessibility and motion

- All controls have screen-reader labels with values ("ISO, 400, manual. Adjustable").
- Dials are also adjustable with TalkBack/VoiceOver increment/decrement actions.
- Never rely on red alone: LIVE has a dot + text; errors have an icon + text.
- Dynamic type up to 200% in Settings/sheets; the HUD truncates gracefully (it hides secondary readouts first).
- Respect reduced motion (no pulsing, no animated sheets beyond a fade).
- Min contrast 4.5:1 for text, 3:1 for UI components.
- Overlays (zebras/peaking) provide alternative colours for colour-blind users.
