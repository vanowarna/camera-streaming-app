# ADR-0005: Our own small HTTP server for snapshot and MJPEG

- Status: Accepted
- Date: 2026-11-06
- Task: P8 (F-10 snapshot, F-11 MJPEG)

## Context

v1 serves `http://<ip>:8080/snapshot.jpg` (one JPEG) and `http://<ip>:8080/mjpeg` (`multipart/x-mixed-replace`) for Home Assistant, scripts and browsers (doc 04). Doc 07 asks for the same Digest login as RTSP, the same lockout, no mobile-data or VPN viewers, strict input limits and a rate limit. Doc 08 left the choice open: our own minimal server, or NanoHTTPD (BSD-3).

Options:

| Option | For | Against |
|---|---|---|
| NanoHTTPD 2.3.1 | Known, small | Unmaintained since 2016; its own thread pool and parser with no head size or time limits we control; Basic/Digest not built in, so the auth code is ours anyway; a new dependency (AGENTS.md H5) |
| Ktor server (CIO) | Maintained, coroutines | Large dependency tree for two GET routes; its own pipeline to audit |
| Own server on blocking `java.net` sockets | No dependency; reuses `DigestAuthenticator`, `AuthThrottle` and the RTSP connection filter; every limit is ours; pure Kotlin, so it is unit-tested locally | We maintain about 400 lines |

## Decision

1. Write our own server in the new pure-Kotlin module `:core:http` (`HttpServer`, `HttpRequestReader`), on plain blocking sockets with **one thread per connection** and **one request per connection** (`Connection: close`, no keep-alive). Only `GET /snapshot.jpg` and `GET /mjpeg`; other paths get 404, other methods 405.
2. Security, shared with RTSP (ADR-0004): the same `DigestAuthenticator` instance (realm `Afterlens`, MD5, stateless nonces) and the same `AuthThrottle` instance, so guesses on either port count together. Wrong login → 401, throttled address → 403. The Digest `uri` must match the request target. **Basic is not accepted** (the "legacy clients" switch of doc 07 is not built yet). The `acceptsConnection` filter refuses mobile-data and VPN viewers after `accept()`.
3. Limits: request line ≤ 2 KB, head ≤ 8 KB, ≤ 32 headers, 10 s to send the head; a write blocked for 10 s drops the viewer; at most 4 HTTP connections (503 beyond); 5 snapshots per second per address (429). Responses carry `Cache-Control: no-store` and no CORS headers.
4. Frames come through the `JpegSource` interface. The Android implementation (`GlJpegSource` in `:core:server`) uses RootEncoder 2.8.1's `GlStreamInterface.takePhoto`, so the JPEG shows exactly what the stream shows (camera or test pattern). It captures **only on request** (a snapshot, or each MJPEG frame while a viewer is connected), scales to fit 1280 × 720 (720 × 1280 portrait) and compresses at quality 85 on the HTTP thread, not on the GL thread. MJPEG runs at 10 fps by default (5–15).
5. The server starts and stops with the stream in `RtspStreamEngine`, on port 8080 (`ServerConfig.httpPort`). If the port is busy, the engine logs `NET_PORT_IN_USE` and RTSP keeps running without HTTP.

## Consequences

- No new dependency, licence or Dependabot entry. The module is tested with real localhost sockets (`HttpServerTest`) and by `emulator-smoke.sh` with `curl --digest`.
- Thread per connection is fine for at most 4 connections; it would not scale to many viewers, which we don't want on a phone.
- `glReadPixels` in `takePhoto` runs on the GL thread at the encoder size. At 15 fps and 1080p this may cost encoder frames on slow phones [VERIFY on a phone in P8]; if it does, lower the MJPEG default or capture at a smaller size.
- Browsers show their own login prompt for Digest; inline `user:pass@` URLs are not supported (doc 04 §3).
