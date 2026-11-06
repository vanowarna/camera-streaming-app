# Forked RTSP server

The files in this folder are a fork of [pedroSG94/RTSP-Server](https://github.com/pedroSG94/RTSP-Server)
1.4.3 (commit `3b54a59`, Apache-2.0), see ADR-0002 and D-84. We forked it because the
security fixes Afterlens needs change how the server works.

Changes from the original:

- **Digest authentication** (RFC 2617/7616, MD5) before anything but `OPTIONS` is served,
  through `:core:security`'s `DigestAuthenticator`; the login then holds for that TCP connection. The original only supported Basic auth (password in
  clear text) and checked it only on `DESCRIBE`, so `SETUP`/`PLAY` were open.
- **Login throttle**: 10 wrong passwords from one address within 60 s block it for 5 minutes
  (403, doc 07 §3). The `AuthThrottle` is shared with the HTTP server.
- **Clients list** (F-15): each viewer has an id (`rtsp-1`, …), its transport and PLAY time;
  `RtspServer.viewers()` lists them and `disconnect(id)` closes that viewer's socket at once.
- **Connection filter**: viewers that reach the phone over mobile data or a VPN are refused
  (`Endpoints.acceptsConnection`). The original listened on every interface.
- **Viewer limit**: more than `maxClients` viewers get `503 Service Unavailable`.
- **Request limits**: lines ≤ 4 KB, ≤ 64 header lines, bodies ≤ 8 KB (`RtspRequestReader`).
  The original read lines and bodies of any size.
- **Encoder start**: waits up to 20 s (was 5 s) for the first SPS/PPS before failing.
- **Handshake timeout**: a viewer must reach `PLAY` within 60 s (time to type the password in VLC).
- **Per-viewer session IDs** (random) instead of one fixed ID shared by all.
- **Path check**: only `rtsp://host:port/<path>` (default `live`) is served; other paths get 404.
- `GET_PARAMETER` keep-alives answered with 200; server name "Afterlens"; each connection's own
  local address is used in its URLs; only `java.net` sockets (the Ktor variant is dropped).

Upstream fixes should be checked at each RootEncoder upgrade (Dependabot cannot see this fork).
