# Afterlens Privacy Policy

Effective date: 14 November 2026. Applies to Afterlens for Android, version 1.0.0 and later.

## The short version

Afterlens does not collect, send, sell or share any personal data with the developer or with
anyone else. It has no account, no cloud service, no analytics, no advertising and no tracking.
The app never connects to the internet on its own. Your video goes only to the devices that you
connect to it on your own network.

## What the app does with your data

| Data | What happens to it | Leaves the phone? |
|---|---|---|
| Camera video | Sent live to the viewers you connect. Never recorded or saved by the app. | Only to viewers on your network who log in with the password shown in the app |
| Microphone sound | Off by default. If you turn it on, it is sent live with the video, like the video. Never recorded. | Same as video |
| Stream password | Created on the phone at first start. Stored only on the phone, encrypted with a key kept in the Android Keystore. | Only if you copy or share it yourself |
| Settings (camera name, ports, video settings) | Stored only on the phone | No |
| Camera name | Shown on the network so apps can find the camera (see "Discovery" below), and written into the video if you turn on on-screen text | To devices on your network |
| App log and crash report | Kept on the phone (a short log in memory and the last crash in a small file). Passwords are removed before anything is written. | Only if you tap **Share report** or **Copy log** and choose where to send it |

The app makes no backups to the cloud and does not copy its data to a new phone.

## Network use

Afterlens is a server on your local network. It does this and nothing else:

- **RTSP stream** (port 8554 by default) and **browser view and snapshot** (HTTP, port 8080 by
  default). Both need the user name and password shown in the app. After 10 wrong passwords in a
  minute, that address is blocked for 5 minutes.
- **Local network only.** The app refuses viewers that reach the phone over mobile data or a VPN
  on the phone.
- **Discovery (mDNS).** While streaming, the phone announces the camera on your local network as
  "Afterlens-" followed by the camera name. If you did not set a camera name, it uses the phone's
  device name (which may contain your name, for example "Anas-Pixel-7a") or its model. You can
  set a neutral camera name in **Settings → Name**.
- **No internet connections.** The app contains no code that contacts a server on the internet:
  no analytics, crash upload, update check, ads or cloud. The only internet addresses in the app
  are links on the About screen (source code, this policy, issues), which open in your browser
  only when you tap them.
- **The stream is not encrypted.** Video and sound travel over your network without encryption
  (the password itself is never sent in clear text). Use the app on a network you trust, such as
  your own home Wi-Fi with WPA2 or WPA3.

## Permissions

| Permission | Why |
|---|---|
| Camera | To stream the video |
| Microphone (optional) | Only if you turn on sound |
| Notifications | To show that the camera is live, with a Stop button |
| Foreground service, wake lock | To keep streaming with the screen off |
| Network access, multicast | To serve the stream and be found on the local network |
| Ignore battery optimization | So the phone does not stop the stream in the background |

The app does not ask for location, contacts, storage, phone or SMS access.

## Copy and share

- When you copy the password or a link that contains it, the app marks it as sensitive, so
  Android 13 and newer hide it in the clipboard preview.
- Screenshots of the Connect sheet (which shows the password) are blocked.
- A shared report contains: app version, phone model, Android version, camera abilities, stream
  state, the last crash and recent log lines. Log lines can include the network addresses of
  viewers. Passwords are removed. You see the text in the share sheet before sending it.

## Your responsibility

Afterlens is a camera. Tell people when they are on camera, and follow your local laws on video
and sound recording. Some places need consent from everyone who is recorded, especially for sound.
Afterlens always shows when it is live: a notification, a LIVE sign in the app and Android's own
camera indicator. There is no way to stream without these signs.

## Children

Afterlens is not made for children and collects no data from anyone.

## Changes

If this policy changes, the new version is published in the source code repository with a new
effective date. The history of changes is visible there.

## Contact

- Questions: open an issue at <https://github.com/vanowarna/camera-streaming-app/issues>.
- Security problems: please report them privately, as described in the
  [security policy](../SECURITY.md).

Developer: vanowarna. Afterlens is free and open-source software (Apache License 2.0).
