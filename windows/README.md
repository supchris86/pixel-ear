# Pixel Ear for Windows

Pixel Ear on your PC: the same screens as the Android app (Material 3 Expressive, Google Sans Flex, wavy battery
rings, connected buttons, colours from your Windows accent colour), plus a tray icon with the battery in its tooltip
and noise control in its menu. Built and tuned for **Nothing Ear (3)** and **Ear (3a)**; other Nothing and CMF earbuds
work with what they support (tested with an Ear (a)).

![Screens](docs/screens-1.png)
![Screens](docs/screens-2.png)

## Features

Battery (left, right, case, with the case's last level kept while it's closed) · noise control (Off, Transparency,
Noise cancelling at Adaptive / High / Mid / Low) · Personal sound · equaliser presets and custom EQ with a live curve ·
Ultra Bass with level · spatial audio · pinch controls per earbud and the Ear (3) case button, including which modes
"Noise control" cycles through · find my earbuds · ear tip fit test · low lag mode · in-ear detection · dual connection
with your other devices listed · firmware version and serial number · start with Windows.

## Install

Download `Pixel-Ear-for-Windows-<version>-setup.exe` from the
[Windows release](https://github.com/supchris86/pixel-ear/releases?q=windows) and run it (installs for your user,
no admin). Pair your earbuds in **Settings → Bluetooth & devices** first. Close Nothing X or any other earbud app:
only one app can use the earbuds' control channel at a time.

Windows SmartScreen may warn that the installer isn't signed; choose **More info → Run anyway**.

Closing the window keeps Pixel Ear in the tray; **Quit** is in the tray menu.

## How it's built

A [Tauri 2](https://tauri.app) app, built on [Nothing X for Mac and Windows](https://github.com/yashraut362/nothing-x-mac)
by Yash Raut (MIT; see `THIRD-PARTY-NOTICES.md`):

- `src-tauri/`: the window, the tray, start with Windows, and the Bluetooth RFCOMM channel through Windows' own
  Bluetooth sockets (`bridge/winsock.rs`).
- `web/core/`: the earbud protocol and state (from Nothing X for Mac and Windows), with Pixel Ear's additions:
  Ear (3) / (3a) pinch controls and case button, the ear tip fit test, the serial number, and corrected noise-cycle
  codes (20 = ANC + Off, 21 = Transparency + Off, as in ear-web).
- `web/app.js`, `web/styles.css`: Pixel Ear's screens.

`npm test` checks the earbud core; `npm start` runs it (Rust and Node needed); open `web/index.html?demo` in a browser
to look around with made-up earbuds. CI (`.github/workflows/windows.yml`) builds the installer on every change.
