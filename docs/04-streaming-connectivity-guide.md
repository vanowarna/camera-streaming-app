# 04 — Streaming & Connectivity Guide (how users access the feed)

| Field | Value |
|---|---|
| Purpose | Every URL, port and client recipe, plus remote access and troubleshooting. This becomes the user-facing docs site later. |
| Status | Approved (examples to be re-tested against each release) |
| Version | 1.0.0 |

## Decisions

| ID | Decision |
|---|---|
| D-14 | One stream path `/live` in v1. A secondary low-resolution path `/low` is a v2 candidate. |
| D-15 | Recommend RTSP over **TCP** for reliability in all client examples. UDP is documented for lowest latency. |
| D-16 | Remote access only through a VPN (Tailscale/WireGuard). Port-forwarding is documented with a strong warning. UPnP is never used. |

## 1. Endpoints

| Output | URL | Release | Auth |
|---|---|---|---|
| RTSP (H.264/H.265 + optional AAC) | `rtsp://<ip>:8554/live` | MVP | Digest |
| RTSP with credentials inline | `rtsp://cam:<password>@<ip>:8554/live` | MVP | Digest |
| Snapshot JPEG | `http://<ip>:8080/snapshot.jpg` | v1 | Digest (Basic if "legacy clients" is on) |
| MJPEG | `http://<ip>:8080/mjpeg` | v1 | same |
| mDNS service | `Afterlens-<name>` (`_rtsp._tcp`, `_http._tcp`) | v1 | — |
| RTSPS | `rtsps://<ip>:8555/live` | v2 | Digest + TLS |

Ports: RTSP 8554/TCP (UDP RTP/RTCP uses dynamic even/odd pairs from 50000 upward), HTTP 8080/TCP. Port 554 needs root on Android, which is why we use 8554, the common unprivileged RTSP port.

> Special characters in passwords must be URL-encoded inside URLs (`@` → `%40`). Generated passwords use only `[A-Za-z0-9]` to avoid this.

## 2. Finding the address

1. The Connect sheet lists every local IPv4 address with a QR code.
2. Set a **DHCP reservation** in your router so the IP never changes (router menu: "LAN → DHCP → Address reservation").
3. v1: find the camera by its mDNS service name, `Afterlens-<name>` (`avahi-browse -rt _rtsp._tcp` on Linux, `dns-sd -B _rtsp._tcp` on macOS). Android's `NsdManager` names the service only, not the phone's host name, so `ping Afterlens-Kitchen.local` does not resolve (P8 finding).

## 3. Client recipes

### VLC (desktop)

Media → Open Network Stream → paste the URL. Lower latency: Tools → Preferences → Show All → Input/Codecs → Network caching = 300 ms.

```bash
vlc --network-caching=300 rtsp://cam:PASS@192.168.1.50:8554/live
```

### ffmpeg / ffplay / ffprobe

```bash
ffprobe -rtsp_transport tcp rtsp://cam:PASS@192.168.1.50:8554/live
ffplay -rtsp_transport udp -fflags nobuffer -flags low_delay -framedrop rtsp://cam:PASS@192.168.1.50:8554/live
# Record 10-minute MP4 segments without re-encoding
ffmpeg -rtsp_transport tcp -i rtsp://cam:PASS@192.168.1.50:8554/live \
  -c copy -f segment -segment_time 600 -reset_timestamps 1 -strftime 1 cam_%Y%m%d_%H%M%S.mp4
```

### OBS Studio

Sources → + → **Media Source** → untick "Local File" → Input: the RTSP URL → tick "Use hardware decoding when available" → Network buffering 0–1 MB. To use it as a webcam in Zoom/Teams/Meet: **Start Virtual Camera**, then pick "OBS Virtual Camera" in the call app.

### Python / OpenCV

```python
import os, cv2
os.environ["OPENCV_FFMPEG_CAPTURE_OPTIONS"] = "rtsp_transport;tcp"
cap = cv2.VideoCapture("rtsp://cam:PASS@192.168.1.50:8554/live", cv2.CAP_FFMPEG)
while True:
    ok, frame = cap.read()
    if not ok: break
    cv2.imshow("Afterlens", frame)
    if cv2.waitKey(1) == 27: break
```

### Frigate

```yaml
cameras:
  kitchen_phone:
    ffmpeg:
      inputs:
        - path: rtsp://cam:PASS@192.168.1.50:8554/live
          input_args: preset-rtsp-generic
          roles: [detect, record]
    detect:
      width: 1280
      height: 720
      fps: 5
```

Tip: use the "Low" or "Standard" preset. Frigate prefers H.264.

### Home Assistant

Settings → Devices & Services → Add Integration → **Generic Camera**:

- Stream source: `rtsp://cam:PASS@192.168.1.50:8554/live`
- Still image URL (v1): `http://192.168.1.50:8080/snapshot.jpg`, authentication Digest, username/password.
- RTSP transport: TCP.

### Blue Iris

Add camera → Network IP → Make "Generic/ONVIF", Model "RTSP H.264/H.265/MJPG/MPEG4" [VERIFY exact labels] → address `192.168.1.50`, media port 8554, path `/live`, user/password → Find/Inspect is not needed (no ONVIF in v1).

### ZoneMinder

Add Monitor → Source Type **FFmpeg** → Source Path `rtsp://cam:PASS@192.168.1.50:8554/live` → Method **TCP** → set the width/height to the stream size.

### Synology Surveillance Station / other NVRs

Add camera → "User define" / "Generic RTSP" → full RTSP URL.

### Browser (v1)

```html
<img src="http://192.168.1.50:8080/mjpeg" alt="Afterlens">
```

(Browsers block inline credentials in many cases; open the URL once to log in, or use a reverse proxy.)

## 4. Use as a webcam on a computer

| OS | Method |
|---|---|
| Windows / macOS | OBS Media Source → Start Virtual Camera |
| Linux | `v4l2loopback` + ffmpeg (below), or OBS |
| Any, via USB without the network | Android 14+ phones with the built-in **USB webcam** mode (Settings → USB → Webcam) [VERIFY per device]. This does not use Afterlens. |

```bash
sudo modprobe v4l2loopback devices=1 video_nr=10 card_label="Afterlens" exclusive_caps=1
ffmpeg -rtsp_transport tcp -i rtsp://cam:PASS@192.168.1.50:8554/live -vf format=yuv420p -f v4l2 /dev/video10
```

## 5. Connection modes

| Mode | Works? | Notes |
|---|---|---|
| Same Wi-Fi | ✅ | The default. Prefer 5 GHz. Disable "AP/client isolation" on guest networks. |
| Phone is the hotspot | ✅ | The laptop joins the phone's hotspot; use the hotspot IP shown (often 192.168.x.1 or 10.x). |
| USB tethering | ✅ | Enable USB tethering; the laptop gets an IP in the tether subnet; use the IP the app shows. |
| Ethernet adapter on phone | ✅ | If the phone supports USB Ethernet. |
| Cellular | ❌ (by design) | The server never binds to cellular interfaces. |

## 6. Remote access

**Recommended: Tailscale** (free personal plan [VERIFY limits]).

1. Install Tailscale on the phone and on the viewing computer/server; log in to the same tailnet.
2. In Afterlens Settings → Network, enable "Allow VPN interfaces" (v1; the default is off).
3. Use the phone's Tailscale IP (100.x.y.z): `rtsp://cam:PASS@100.x.y.z:8554/live`.

WireGuard works the same way with your own server.

**Port-forwarding (not recommended):** it exposes a cleartext video protocol to the internet. If you must, forward an unusual external port, keep authentication on, and accept that the video is not encrypted until RTSPS (v2).

## 7. Kiosk and dedicated-device tips (advanced)

- Keep the phone on a charger and enable the OS "battery protection / 80% limit" (doc 06).
- Android: disable OS auto-updates at night, or schedule them.
- Device-owner / kiosk mode (for example with an MDM or `dpm set-device-owner`) can keep Afterlens pinned. This is documented for experts only [VERIFY workflow].

## 8. Troubleshooting

| Symptom | Likely cause | Fix |
|---|---|---|
| "Connection refused" | Wrong IP/port, streaming stopped | Check the Connect sheet; tap Start |
| `401 Unauthorized` | Wrong password / client sends Basic | Re-copy credentials; enable "legacy clients" if the client only supports Basic |
| Works on phone hotspot, not on home Wi-Fi | Client isolation / guest network | Use the main SSID or disable isolation |
| Plays a few seconds, then freezes | UDP blocked/lossy | Use `rtsp_transport tcp` |
| Green/grey smearing | Packet loss, bitrate too high | Lower the preset, move closer to the AP, use 5 GHz |
| Stops after some minutes with screen off | OEM battery killer | Settings → Battery → Unrestricted for Afterlens; see dontkillmyapp.com |
| High latency (> 2 s) | Client buffering | VLC network caching 300 ms; ffplay `-fflags nobuffer` |
| H.265 won't play | Client lacks HEVC | Switch the codec to H.264 |
| Windows firewall blocks VLC | Firewall | Allow VLC on private networks |
