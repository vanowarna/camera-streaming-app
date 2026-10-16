# ADR-0004: Fork the RTSP server for security

- Status: Accepted
- Date: 2026-10-16
- Task: P5-T02, P5-T03, P5-T05
- Supersedes: ADR-0002 decision 3 (location and scope of the fork)

## Context

ADR-0002 found that RTSP-Server 1.4.3 accepts Basic auth only, checks it only on `DESCRIBE`, listens on every interface (including mobile data), shares one session ID between all viewers, and reads requests of any size. Doc 07 requires Digest auth on every request, no mobile-data exposure, per-viewer sessions and input limits. These fixes change how the server handles requests, so a thin wrapper is not enough.

## Decision

1. Fork the server part of RTSP-Server 1.4.3 (commit `3b54a59`, about 1,100 lines: `server/`, `socket/`, `util/`) into `:core:server`, package `io.github.vanowarna.afterlens.core.server.rtsp`, instead of a separate `third_party/` module. It is small, it only works with our `AfterlensRtspStream`, and one module keeps the build simple. Apache-2.0 headers are kept, with our copyright added; `NOTICE` names the fork; the folder's `README.md` lists every change.
2. Security logic that needs no Android lives in the new pure-Kotlin module `:core:security` so it is unit-tested on any machine: `DigestAuthenticator` (stateless HMAC nonces, `stale=true`, constant-time compares), `Credentials` (generated 16-character passwords, masked `toString`), `AuthThrottle` (5 failures/minute → 1-minute block), `RtspRequestReader` (4 KB lines, 64 headers, 8 KB bodies).
3. Connection filtering happens after `accept()` by the interface that owns the connection's local address (`Endpoints.acceptsConnection`), not by binding to one address. This keeps working when Wi-Fi, hotspot and USB tethering come and go, without restarting the server.
4. A successful login holds for the rest of that TCP connection, so hours-long sessions don't fail on an expired nonce in a keep-alive.
5. The RTSP-Server JitPack dependency is removed. RootEncoder (which provides the RTP packetizers the fork uses) stays a dependency.

## Consequences

- Dependabot no longer sees the server code: check upstream RTSP-Server changes at every RootEncoder upgrade (listed in the fork's README).
- The fork is about 30% changed, well under the 50% "write our own server" threshold from ADR-0002.
- A fuzz workflow for the request reader (P5-T05 `fuzz.yml`) is deferred to P6; unit tests cover the limits now.
