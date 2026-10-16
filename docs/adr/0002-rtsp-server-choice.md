# ADR-0002: RTSP server on Android

- Status: Accepted for P2–P4; decision 3 superseded by [ADR-0004](0004-rtsp-server-fork.md) (2026-10-16)
- Date: 2026-10-13
- Task: P2-T01 (spike)

## Context

Doc 08 chose RootEncoder + RTSP-Server (both Apache-2.0, pedroSG94) behind our own interfaces. P2-T01 asked for a source audit before building on it. Audited: RTSP-Server **1.4.3** (commit `3b54a59`, 2026-09-04), RootEncoder **2.8.1** (tag `2.8.1`).

## Findings

| Area | What the code does | Impact on Afterlens |
|---|---|---|
| Model | `RtspServer` accepts TCP connections, one `ServerClient` per client, fan-out of the same encoded frames | ✅ Multi-client works without re-encoding (D-08) |
| Transports | RTP over UDP and TCP-interleaved, chosen per SETUP | ✅ |
| Codecs | H.264, H.265 (also AV1/VP8/VP9), AAC/Opus/G.711 | ✅ |
| Auth | **Basic only**, checked **only on DESCRIBE**; `WWW-Authenticate: Basic realm="pedroSG94"` | ❌ Doc 07 requires Digest (T2) and auth on every request. SETUP/PLAY without DESCRIBE are not challenged. |
| Binding | `ServerSocket(port)` / `bind("0.0.0.0")`: **all interfaces, including cellular** | ❌ Violates D-24 / doc 07 §5 |
| Sessions | `ServerCommandManager` is shared by all clients (`protocol`, ports); upstream TODO "Use different session per client" | ⚠️ Mixed UDP/TCP clients may interfere |
| Path | The request path is ignored: any `rtsp://ip:port/anything` plays | ⚠️ Cosmetic; `/live` is still what we document |
| Limits | No max clients, no header/size limits found in the request reader | ❌ Doc 07 T4/T5 |
| Audio | `StreamBase` starts the audio encoder unconditionally; it must be prepared even when audio is off, and the server needs `setOnlyVideo(true)` | ✅ Handled in our adapter |
| Keyframes | `requestKeyframe()` is available on the stream | ✅ |
| Logging | Logs "basic auth success/error", never the password | ✅ |
| Licence / activity | Apache-2.0; active (RootEncoder commits in Oct 2026) | ✅ |

## Decision

1. **P2–P4: use RTSP-Server 1.4.3 as is**, wrapped in our own `StreamEngine` interface (`:core:stream`), implemented by `RtspStreamEngine` (`:core:server`). Our adapter extends RootEncoder's `StreamBase` directly (like `RtspServerStream`) so it can call `setOnlyVideo`.
2. During P2–P4, streaming is only reachable from **debug builds** (test pattern) and the in-app Start button. Users are told it is not secure yet; no public release ships before P5.
3. **P5 (security) replaces the gaps:** vendor a fork of RTSP-Server into `third_party/rtsp-server/` (Apache-2.0, keep NOTICE) and add Digest auth on every method, interface binding (no cellular), per-client sessions, max clients, request size limits, and path checking. Contribute fixes upstream where accepted. If the fork grows past roughly 50% rewritten, switch to our own Kotlin server (shared design with the iOS server, doc 09 §4) with a new ADR.

## Consequences

- Fast route to a working stream for P2–P4 with little code.
- P5 has a known, bounded amount of server work (tasks P5-T02, P5-T03, P5-T05).
- The `StreamEngine` interface keeps the rest of the app independent of whichever server we end up with.
