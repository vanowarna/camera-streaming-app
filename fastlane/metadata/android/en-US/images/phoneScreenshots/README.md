# Phone screenshots (to add)

F-Droid shows the PNG files in this folder on the app's page. They must come from a real phone,
so the owner adds them by hand. Emulator screenshots show only a test camera, which looks wrong
in a store.

## What to capture (4 to 6 pictures)

1. The Live screen while streaming (red LIVE tally, the link on screen).
2. The Connect sheet with the QR code. **Turn "Include password" off first.** Android blocks
   screenshots of this sheet on purpose (it shows the password). If you get a black picture or a
   "can't take screenshot" message, skip this one.
3. The Pro controls (a dial open, for example exposure).
4. The Viewers sheet with at least one viewer (open the stream in VLC first).
5. Settings.
6. Optional: VLC or Home Assistant on your computer showing the stream (a computer screenshot,
   cropped to a phone-like portrait shape, is fine).

Point the camera at something tidy, with no people, house numbers or private papers in view.

## How

1. On the phone, open the screen you want.
2. Press **Power + Volume down** together. The picture is saved in Gallery → Screenshots.
3. Copy the pictures to your computer (USB cable, or send them to yourself).
4. Rename them `1.png`, `2.png`, … in the order they should appear, and put them in this folder.
   If your phone saved JPG files, convert them to PNG first (for example open them in Paint and
   use "Save as" → PNG).
5. Commit them in a pull request into `develop`.
