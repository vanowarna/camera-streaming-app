# Changelog

All notable changes to this project are documented here. The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and this project uses [Semantic Versioning](https://semver.org/).

## [Unreleased]

### Added

- Design documentation set (docs 00–21), ADR-0001, agent handbook.
- Phase 0: licence, community files, GitHub templates, docs/hygiene/security workflows.
- Phases 1–2: Android app skeleton, CI, RTSP streaming core with a test pattern.
- Phase 3: live camera streaming with preview, flip, HUD and quality presets.
- Phase 4: background streaming (foreground service, Stop notification, battery and Xiaomi tips).
- Phase 5: Digest password on every stream, QR Connect sheet, forked RTSP server with limits.
- Phase 6: custom video settings with scroll wheels (size, fps, bitrate, keyframe), stream
  orientation taken from the phone at START and locked while streaming, landscape layout,
  stabilization option, watchdog that restarts failed or stalled streams, heat protection, crash
  and diagnostics report, soak-test tool, development builds on GitHub Releases.
- Phase 7: Pro camera controls (zoom, exposure, ISO/shutter, focus, white balance, torch), H.265
  option on phones that support it, optional microphone audio (AAC).
- Phase 8: HTTP snapshot and MJPEG for browsers and Home Assistant, mDNS discovery, viewers list
  with Disconnect, wrong-login lockout, date-time and name burned into the video.
- Phase 9: new "Monitor" design (Geist fonts, new icon, live screen with the link on screen,
  dial-based Pro controls, problem cards with one fix), first-run welcome, Settings (camera name,
  ports, viewer limit, go live on open, dim while live), About, health checks, Quick Settings tile,
  Copy link in the notification.
