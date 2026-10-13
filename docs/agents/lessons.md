# Lessons learned

Gotchas that cost time, with the fix. Add an entry whenever something surprises you or takes more than ~15 minutes. Newest at the bottom.

Template:

```markdown
### L-NNN <short title> (YYYY-MM-DD, task ID)
- **Symptom:** what you saw (error text)
- **Cause:** why
- **Fix:** what worked
- **Prevent:** rule/check to avoid it next time
```

---

### L-001 No maintained open-source iOS RTSP *server* exists (2026-10-13, Phase 1)
- **Symptom:** Searching for an iOS equivalent of RTSP-Server found only publishers (HaishinKit: RTMP/SRT/WHIP; RootEncoder-iOS: an unstable client) or closed-source apps.
- **Cause:** Niche need; App Store apps keep their servers closed.
- **Fix:** Plan our own Swift RTSP/RTP server (doc 09 §4, P12).
- **Prevent:** Don't spend time re-searching; check this entry first.

### L-002 Search results disagree on library versions (2026-10-13, Phase 1)
- **Symptom:** mvnrepository showed RootEncoder 2.4.5; the GitHub README shows 2.8.1.
- **Cause:** RootEncoder is published on JitPack; mvnrepository's index is stale.
- **Fix:** Trust the project README / JitPack / GitHub releases.
- **Prevent:** Verify dependency versions at the source (GitHub releases or JitPack), not aggregators.

### L-003 Camera foreground services and boot (2026-10-13, design)
- **Symptom:** "Auto-start streaming at boot" looks easy but isn't allowed.
- **Cause:** Android 12+ background FGS start limits; Android 15 forbids starting camera-type FGS from `BOOT_COMPLETED` [VERIFY exact rule in P4].
- **Fix:** A "Tap to resume" notification after boot (F-22).
- **Prevent:** Start camera FGS only from a visible Activity or a user action.

### L-004 Name checks need more than one search (2026-10-13, naming)
- **Symptom:** "TallyCam" passed a quick web search but the owner found it already exists.
- **Cause:** A single general web search misses store listings and small products.
- **Fix:** Renamed to Afterlens after several searches (apps, GitHub, brand).
- **Prevent:** For any name, search the Play Store, App Store, F-Droid, GitHub, USPTO/EUIPO and the domain before adopting it; record the evidence in doc 14.
