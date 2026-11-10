# Afterlens — Design System & UI Brief ("Monitor", v2)

| Field | Value |
|---|---|
| Purpose | The self-contained design brief for every Afterlens screen. It needs no other file. |
| Status | Approved by the owner (P9) |
| Version | 2.0.0 (replaces the v1 "RED cinema" brief) |
| Visual reference | Design canvas: <https://claude.ai/artifact/VnJ1BEiHyi9KvHamUXwzBT> (17 boards: foundations, components, flow, 14 screens) |
| Code | `android/core/designsystem` (tokens, Geist fonts, components, icons) |

## Decisions

- **Dark only.** The app is a monitor: true black around the picture.
- **Red means on air.** Signal red `#FF3B30` marks one thing only: the stream is live. It is never used for selection, focus or buttons.
- **Actions are white.** Primary buttons are a white fill with black text; a switch that is on is a white track with a black thumb.
- **Geist and Geist Mono**, bundled (SIL OFL 1.1). Every number is mono, so readouts never jump.
- **Square, not bubbly.** Small radii and hairlines. The record button is the only round control.
- **No shadows, no gradients, no glass blur in Android code.** Elevation is tone (Base, Layer 1, Layer 2).
- **Red is never the only signal.** Every state also has a word and a shape (disc vs. square, round vs. square dot).
- **Material 3 underneath.** `AfterlensTheme` maps Material roles to these tokens, so stock Material components look right; custom components cover what Material does differently.

## 1. Product summary

Afterlens turns a phone into a network camera (RTSP/IP camera, CCTV source, OBS webcam) on the local Wi-Fi. Free and open source, no account, no cloud. Users: home-lab and CCTV hobbyists first, streamers second. Core loop: open, tap the red button, copy the link or scan the QR, lock the phone.

## 2. Principles

1. **A monitor, not a toy.** Built like a broadcast monitor: true black around the picture, precise numbers, nothing decorative.
2. **Red means on air.** Signal red is used for one thing only: the stream is live. Actions are white.
3. **The picture is never covered.** Chrome sits in two translucent bands, top and bottom. Sheets stop at half height while live.
4. **Square, not bubbly.** Rectangular controls with small radii and hairlines. Round shapes are reserved for the record button.
5. **Plain words.** "2 watching", not "Clients: 2". Every warning names the cause and offers one fix.
6. **Two levels.** Start, link, QR for everyone. Pro dials, codecs and ports one tap deeper.

## 3. Colour

Kotlin: `AfterlensColors.<Token>`. Contrast is against Base `#0A0A0B`.

| Token | Hex | Use | Contrast |
|---|---|---|---|
| `VideoBlack` | `#000000` | Around the picture, letterbox | — |
| `Base` | `#0A0A0B` | App background; text on white | — |
| `Layer1` | `#141416` | Sheets, grouped lists, notices | — |
| `Layer2` | `#1D1D20` | Inputs, selected rows, keys, secondary and deck buttons | — |
| `Hairline` | `#27272B` | 1 dp separators and outlines | — |
| `LineStrong` | `#34343A` | Outline buttons, tags, switch-off track | — |
| `ControlInactive` | `#3F3F46` | Sheet grabber, busy record ring, disabled switch thumb | — |
| `TextPrimary` | `#FAFAFA` | Text, primary button fill, switch-on track | 19.3 |
| `TextBody` | `#D4D4D8` | Long body copy over video, sparklines | — |
| `TextSecondary` | `#A1A1AA` | Labels, captions, values | 7.9 |
| `TextTertiary` | `#7C7C85` | Hints, inactive values, major ruler ticks | 4.6 |
| `TextDisabled` | `#52525B` | Disabled text, minor ruler ticks | — |
| `SignalRed` | `#FF3B30` | LIVE only: tally, record disc/square, tally line, critical notice bar | 5.4 |
| `SignalRedText` | `#FF8A82` | Destructive text ("New password"), STOPPED tally text | — |
| `SignalRedDim` | `#5A1A16` | Record disc while starting | — |
| `SignalRedNight` / `TextNight` | `#B3241C` / `#8E8E96` | Dimmed live screen (screen saver) | — |
| `Amber` | `#FFB020` | Warnings: warm, reconnecting | 10.8 |
| `AmberSurface` | `#3D2A08` | Fill of the RECONNECTING tally | — |
| `Green` | `#30D158` | Healthy: 6 dp dots and the "Copied" confirmation only | 9.7 |
| `ChromeScrim` | Base at 72 % | Chips, quality line, histogram over video | ≥ 4.5 on any picture |
| `ChromeScrimStrong` | Base at 78 % | Signal strip over video | — |
| `ChromeDivider` | white at 10 % | Dividers inside chrome over video | — |
| `GridLine` | white at 18 % | Rule-of-thirds grid | — |

Elevation is tone, never shadow: video (black) → Layer 1 (sheet) → Layer 2 (field, key).

## 4. Typography

Kotlin: `AfterlensType.<Style>`; families `GeistFamily` (400/500/600/700) and `GeistMonoFamily` (400/500). Both are variable fonts (`res/font/geist.ttf`, `geist_mono.ttf`); each weight is a variation instance.

| Style | Family | Size / line | Weight | Tracking | Use |
|---|---|---|---|---|---|
| `Display` | Geist | 32/38 | 600 | −0.03 em | Screen and onboarding titles ("Ready to stream") |
| `Title` | Geist | 22/28 | 600 | −0.02 em | Sheet titles ("Connect") |
| `Headline` | Geist | 17/22 | 600 | — | Section heads ("Steady picture") |
| `Body` | Geist | 15/22 | 400 | — | Body text, list-row titles |
| `Callout` | Geist | 13/18 | 400 | — | Notice bodies, hints ("Changes apply on the next start.") |
| `Caption` | Geist | 12/17 | 400 | — | Row subtitles, footers, deck labels |
| `Label` | Geist | 11/14 | 500 | +0.08 em, UPPER CASE | Section labels ("SHUTTER SPEED") |
| `Readout` | Geist Mono | 28/32 | 500 | −0.02 em | Dial value, timer ("01:24:07") |
| `Data` | Geist Mono | 13/18 | 400 | — | Links, addresses, "1080p · 30 fps · 6.0 Mb/s" |
| `Cap` | Geist Mono | 10/12 | 400 | +0.04 em, UPPER CASE | Signal-strip captions ("FPS") |

Sizes are `sp`, so they follow the user's font size.

## 5. Space, radius, size, motion, icons

| Token (`AfterlensDimens`) | Value |
|---|---|
| Spacing (`Space4` … `Space48`) | 4, 8, 12, 16, 20, 24, 32, 48 (4 dp grid) |
| `ScreenMargin` | 16 |
| `Hairline` | 1 |
| `RadiusChip` | 6: chips, keys, tally, histogram |
| `RadiusSmallButton` | 8: 40 and 36 dp buttons, close button |
| `RadiusButton` | 10: 48/52 dp buttons, link field, segmented track |
| `RadiusGroup` | 12: groups, cards, notices, deck buttons |
| `RadiusSheet` | 22: top corners of sheets |
| `MinTouchTarget` | 48 (smaller visuals keep a 48 dp touch area) |
| `RecordButton` | 76 |
| `DeckButton` | 52 |
| `TallyHeight` | 28 |
| `SignalLine` | 3: tally line, notice side bar |
| `IconSize` / `IconSizeSmall` | 22 / 16 |

Shapes: `AfterlensShapes.Chip`, `SmallButton`, `Button`, `Group`, `SheetTop`.

**Motion** (`AfterlensMotion`): presses 120 ms, sheets 220 ms, easing cubic-bezier (0.2, 0, 0, 1). `rememberReduceMotion()` is true when the user removed animations; then nothing moves (switches and dials snap, the record-button arc stops, sheets cross-fade). The tally never blinks. Helpers: `pressSpec(reduce)`, `sheetSpec(reduce)`.

**Icons** (`AfterlensIcons`, Compose `ImageVector`s, no icon library): 24 dp grid, 1.6 stroke, mitred joins, outline only. Set: Camera, Qr, Flip, Sliders (settings), Eye, Shield, Moon (dim), Lock, Torch, ChevronRight, ChevronDown, Close, Check, Back, Copy, WifiOff, Monitor, Globe, Home, Bell, Mic, Battery, Alert, Lens (brand glyph). 22 dp in 48 dp targets and deck buttons; 14–16 dp in buttons and chips.

## 6. Components (`:core:designsystem`)

| Component | States / variants | Notes |
|---|---|---|
| **RecordButton** | STANDBY (white ring, red disc), STARTING (grey ring, spinning white arc, dim disc, not tappable), LIVE (white ring, red rounded square), DISABLED (grey ring, grey disc) | 76 dp, the only round control. Disc = start, square = stop. No long-press. |
| **Tally** | Standby (Layer 2, outlined grey square), Starting (Layer 2, white outline), Live (red fill, white square, LIVE + mono timecode), Reconnecting (amber on amber surface, "2/5"), Stopped (red outline, red text, "!" mark) | 28 dp, radius 6. Never blinks. Spoken as "Live, 01:24:07". |
| **TallyLine** | Red (live), amber (reconnecting), absent otherwise | 3 dp strip under the top bar. |
| **Buttons** | Primary (white), Secondary (Layer 2), Outline (strong hairline), Destructive text (`#FF8A82`), Quiet text (grey); sizes Large 52, Regular 48, Small 40, Compact 36; optional leading icon; disabled = Layer 1 fill, `#52525B` text | One primary per view. |
| **SegmentedControl** | Selected = white fill, black 600 text; others grey 500 | Regular (36 dp segments on Layer 2, shares width); Compact mono (30 dp, on Base, wraps) for codec and keyframe. |
| **AfterlensSwitch** | On (white track, black thumb), off (`#34343A` track, grey thumb), disabled (Layer 2, `#3F3F46`) | 44 × 26. |
| **ListGroup + rows** | Value + chevron, title + subtitle (+ amber subtitle for a pending fix), switch row, destructive row, leading icon tile, trailing button | Layer 1, radius 12, hairlines between rows, upper-case section label above. |
| **LinkField / LinkRow** | Copy (white button) → Copied (green check + "Copied", announced) | Mono URL, protocol tag. LinkRow is the in-group variant with a caption. |
| **Notice** | WARNING (amber bar), CRITICAL (red bar), INFO (white bar); optional one action (primary or outline, 36 dp) | One cause, one fix. 3 dp side bar. |
| **ConfirmationToast** | White pill with check ("Link copied") | 40 dp, announced politely. |
| **SheetScaffold / SheetHeader / SheetGrabber** | With or without close | Layer 1, 22 dp top radius, 36 × 4 grabber, Title + 36 dp close. Half height while live. |
| **SignalStrip** | Cells: caption, mono value, optional dot, optional sparkline | Over video, Base 78 %, 46 dp; fills width (portrait) or hugs content (landscape). |
| **ChromeChip** | Text or mono, optional icon / dot / chevron, tappable or not, 32 or 28 dp | Over video, Base 72 %, radius 6 ("2 watching", "1080p · 30 fps · H.264"). |
| **DeckButton** | With label (portrait) or icon only (landscape rail), disabled | 52 dp Layer 2 square, radius 12, caption under it (Connect, Flip, Dim). |
| **Dial** | Drag, TalkBack step, reset to auto | Ruler slides under a fixed white index; long tick + label every 3 stops; haptic tick per stop; double-tap value = Auto. |
| **ReadoutTab** | Selected (white caption + 2 dp underline), value dimmed when automatic | Pro control strip (ZOOM, EV, ISO, SHUT, FOCUS, WB). |
| **Histogram** | 16 bars | 108 × 54, Base 72 % over video. |
| **StatusDot / IconTile / SectionLabel / HairlineDivider / AfterlensIconButton** | — | Small building blocks. Dots: green round = OK, amber square = attention. |

## 7. Screen inventory (the 17 boards)

| # | Board | What it shows |
|---|---|---|
| A | Foundations | Mark, principles, colour roles, elevation, type, space/radius, icons and motion |
| B | Components and states | Everything in §6 |
| C | How the app flows | Welcome → Permissions → Live standby → Live → sheets; problems and recovery paths |
| 01 | Welcome | Live picture with tally line, "Any phone. A real network camera.", RTSP / MJPEG / JPEG list, Get started (Large primary) |
| 02 | Permissions | Step 2/3; Camera (Allowed), Notifications (Allow), No battery limits (Open), Microphone (Later); Continue / Skip for now |
| 03 | Live · standby | STANDBY tally, camera name, settings; preview with thirds grid, quality chip, Wi-Fi chip; deck: Connect · record (disc) · Flip; hint line |
| 04 | Live · streaming | LIVE tally + timer, PRO button, red tally line; "2 watching" chip; signal strip; link field + QR button; deck: Dim · record (square) · Flip; "You can lock the phone." |
| 05 | Live · dimmed | Black screen, dim red square + mono timer, "LIVE · 2 watching · 30 fps", "Tap anywhere to wake"; text drifts every minute |
| 06 | Live · landscape | Picture full height, chips top-left, signal strip bottom-left, control rail on the right (PRO, Connect, record, Flip, Dim) |
| 07 | Lock screen | Notification "Live · Kitchen", mono "01:24:07 · 2 watching · 1080p30", Stop / Copy link; Quick Settings tile on/off; status-bar glyph |
| 08 | Connect | Sheet: QR (with "Include password" switch), Links group (RTSP primary copy, MJPEG, snapshot), Login · Digest (user, password Show), "Discoverable as …", New password |
| 09 | Video | Sheet: preset segmented control + mono summary; wheels for size / fps / Mb/s; codec and keyframe compact segments; Steady picture, Sound, Date and name on video (+ corner picker); Done |
| 10 | Pro controls | Histogram and focus box over video; ReadoutTab strip; dial with value; AE lock · Torch · All auto |
| 11 | Viewers | Half sheet: "Watching now 3", rows (IP, protocol · duration · data, Disconnect), Blocked list (amber square), help line |
| 12 | Settings | Back, Display title; groups: This camera, Network (mono values), Keep running (amber subtitle), Help (Diagnostics, About and licences) |
| 13 | Diagnostics | Checks (dot + name + mono detail), recent log (mono on black), Share report / Copy log |
| 14 | Problems and fixes | RECONNECTING tally + amber line, "Restarting the camera"; notices: Phone is warm, No Wi-Fi, Android stopped the stream, Camera is busy |

### Copy rules

- Plain words, sentence case; labels and tally words are upper-cased by the component.
- Counts as people say them: "2 watching", "3 viewers".
- Every problem: what happened + what we did or what to do + one button ("Fix battery setting").

## 8. Brand: icon and notification glyph

- **App icon** (132-unit grid): black squircle; white lens ring r 34, stroke 12; dark centre r 12 `#1D1D20`; red tally square 14 × 14, radius 3, at (94, 26). Android: adaptive icon with a black background layer, the ring/centre/square foreground scaled into the 72 dp visible area, and a monochrome layer (ring + square) for themed icons (Android 13+).
- **Status-bar glyph** (`ic_stat_live`): ring r 38, stroke 16, plus a 20 × 20 radius-4 square at (98, 16), white only.
- The square is the same red that marks LIVE everywhere, so the icon says what the app does.

## 9. Accessibility

- Contrast: text ≥ 4.5:1, UI parts ≥ 3:1 (table in §3). Over video, chrome uses Base at 72–78 % so text stays readable on any picture.
- Touch targets ≥ 48 dp; the record button is 76 dp. Smaller visuals (40/36 dp buttons, 36 dp close) keep a 48 dp touch area.
- Never colour alone: LIVE has a word, a square and the stop shape; dots differ in shape (round OK, square attention).
- TalkBack: every control has a label; the tally reads "Live, 01:24:07" or "Reconnecting, attempt 2 of 5"; switch rows read as one switch; segmented controls are radio groups; the Dial is an adjustable range (swipe up/down steps one stop) with a "Back to automatic" action; "Copied" and toasts are announced.
- Font scaling: all text in `sp`; rows grow in height; chrome over video truncates secondary readouts first.
- Reduce motion: no spinning arc, no animated thumb or ruler; sheets cross-fade. The tally never blinks in any mode.
- Haptics: a light tick per dial stop only.
