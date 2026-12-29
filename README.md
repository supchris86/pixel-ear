<p align="center"><img src="docs/icon.png" width="128" alt="Pixel Ear icon"></p>

<h1 align="center">Pixel Ear</h1>

<p align="center">A companion app for <b>Nothing earbuds</b>, designed like the rest of a Pixel.<br>
For <b>Android</b> and <b>Windows</b>.</p>

<p align="center"><img src="docs/screenshots/android-strip.png" width="860" alt="Pixel Ear on Android: home in light and dark, Sound, Controls"></p>

Pixel Ear does what Nothing X does, in Google's Material 3 Expressive style: colours from your wallpaper (or your
Windows accent colour), Google Sans, wavy battery rings, connected button groups, bottom sheets, a Quick Settings tile
and a home screen widget.

Built and tuned for **Nothing Ear (3)** and **Ear (3a)**. Other Nothing and CMF earbuds connect too, with the
controls they share (tested on Ear (a) with the Windows app).

> Pixel Ear is an independent app. It isn't made by or affiliated with Nothing Technology or Google.

## Download

| | |
| --- | --- |
| **Android** (Android 12 or newer) | `PixelEar-<version>-release.apk` from the [releases](https://github.com/supchris86/pixel-ear/releases) |
| **Windows** (10 and 11) | `Pixel-Ear-for-Windows-<version>-setup.exe` from the [Windows releases](https://github.com/supchris86/pixel-ear/releases?q=windows) |

Pair your earbuds in your phone's or PC's Bluetooth settings first, and close Nothing X: only one app can use the
earbuds' control channel at a time.

## Features

| | Ear (3) | Ear (3a) |
| --- | --- | --- |
| Battery: left, right, case (charging shown; the case's last level is kept while it's closed) | ✓ | ✓ |
| Noise control: Off, Transparency, Noise cancelling (Adaptive, High, Mid, Low) | ✓ | ✓ |
| Personalised ANC (Android) / Personal sound (Windows) | ✓ | |
| Equaliser presets: Balanced, More bass, More treble, Voice | ✓ | ✓ |
| Custom EQ (bass, mid, treble ±6 dB) with a live curve | ✓ | ✓ |
| Ultra Bass with level | ✓ | |
| Spatial audio | ✓ | ✓ |
| Controls: double, triple, hold and double-hold pinches per earbud; which modes "Noise control" cycles through | ✓ | ✓ |
| Case button (Talk / Super Mic, voice assistant) | ✓ | |
| Pinch both earbuds | | ✓ |
| Find my earbuds (left / right) | ✓ | ✓ |
| Ear tip fit test | ✓ | ✓ |
| Low lag mode, in-ear detection | ✓ | ✓ |
| Dual connection, with your other devices listed (connect / disconnect them) | ✓ | ✓ |
| Firmware version and serial number | ✓ | ✓ |
| My EQ: saved custom EQs, shared by QR code or link (Android scans them; Windows reads pasted links) | ✓ | ✓ |

**Android only:** Quick Settings tile (tap to step Off → Transparency → Noise cancelling; shows the battery) and a
home screen widget with the battery of both earbuds and the case.
**Windows only:** a tray icon with the battery in its tooltip and noise control in its menu; starts with Windows. And in
**This PC**:

- **Keyboard shortcuts** that work in any app: Ctrl + Alt + N cycles noise control, Ctrl + Alt + L turns low lag on
  or off, Ctrl + Alt + B turns Ultra Bass on or off. Pick other letters, or turn them off; Pixel Ear says when another
  app already uses one.
- **App profiles**: noise control, EQ (including your saved ones), low lag and Ultra Bass that switch by themselves
  while an app is in front (low lag for a game, Ultra Bass for Spotify) and go back when you leave it, unless you
  changed them yourself meanwhile.
- **Keep stereo sound**: turns the earbuds' headset mode (Hands-Free) off on this PC, so an app opening the
  microphone can't drop music to call quality. The earbuds' microphone doesn't work on the PC while it's on.
- **Instant reconnect**: the earbuds reconnect about a second after Windows connects them, and straight away after the
  PC wakes from sleep.

The shortcuts, app profiles, stereo lock and reconnect after sleep follow
[Nothing X for Windows](https://github.com/itsraatul/nothing-x-windows) by Raatul (MIT).

Features that need a Nothing phone (Essential Space, the news reader, recording) are shown only as labels if the
earbuds already have them set. To look around without earbuds: About → Demo (Android), or open
`windows/web/index.html?demo` in a browser.

**Not yet:** firmware updates (Nothing X still does those: a failed update can leave earbuds unusable, and the update
protocol hasn't been documented), Advanced EQ profile editing, and the Super Mic / walkie-talkie / call transparency
and LDAC switches, whose commands aren't known yet. A Bluetooth log (Developer options → Bluetooth HCI snoop log)
taken while changing them in Nothing X would let them be added.

## Screenshots

### Android

| Home | Dark | Not connected | Sound | Controls |
| --- | --- | --- | --- | --- |
| ![](docs/screenshots/android/01-home.png) | ![](docs/screenshots/android/02-home-dark.png) | ![](docs/screenshots/android/03-disconnected.png) | ![](docs/screenshots/android/04-sound.png) | ![](docs/screenshots/android/05-controls.png) |

| Find my earbuds | Fit test | Connection | About |
| --- | --- | --- | --- |
| ![](docs/screenshots/android/06-find.png) | ![](docs/screenshots/android/07-fit.png) | ![](docs/screenshots/android/08-connection.png) | ![](docs/screenshots/android/09-about.png) |

### Windows

<p><img src="docs/screenshots/windows/real-ear-a.png" width="300" alt="Pixel Ear for Windows connected to a Nothing Ear (a)"></p>

*Connected to a Nothing Ear (a), on Windows 11 in dark mode.*

| Home | Sound | Controls | Pinch and hold | Find my earbuds |
| --- | --- | --- | --- | --- |
| ![](docs/screenshots/windows/01-home.png) | ![](docs/screenshots/windows/03-sound.png) | ![](docs/screenshots/windows/04-controls.png) | ![](docs/screenshots/windows/05-gesture.png) | ![](docs/screenshots/windows/06-find.png) |

| Fit test | Connection | About (dark) |
| --- | --- | --- |
| ![](docs/screenshots/windows/07-fit.png) | ![](docs/screenshots/windows/08-connection.png) | ![](docs/screenshots/windows/09-about.png) |

The screenshots other than the Ear (a) one use made-up Ear (3) earbuds and Pixel Ear's own colours; on a phone or
PC the colours follow your wallpaper or accent colour.

## How it works

The earbuds have a control channel next to the audio: an RFCOMM socket (service
`aeac4a03-dff5-498f-843a-34487cf133eb`). Each message is `55 60 01`, a 16-bit command, a 16-bit length, a sequence
number, the payload and a CRC-16/MODBUS.

**Android** (`app/`, Kotlin, Jetpack Compose): `protocol/` has the framing (`Frame.kt`), the commands
(`EarProtocol.kt`), what each model supports (`EarModel.kt`, from Nothing X's own model list), the parser
(`EarState.kt`) and every request (`EarRequests.kt`). `ProtocolTest` checks them against real packet shapes,
including Ear (3)'s default controls. The connection opens while the app, tile or widget needs it and closes 15
seconds after; when Nothing earbuds connect, Pixel Ear reads their battery for a moment so the widget and tile stay
current.

**Windows** (`windows/`, Tauri 2): built on [Nothing X for Mac and Windows](https://github.com/yashraut362/nothing-x-mac)
by Yash Raut (MIT): its Bluetooth transport through Windows' own Bluetooth sockets and its earbud core, with Pixel
Ear's additions (Ear (3) / (3a) controls and case button, fit test, serial number, corrected noise-cycle codes) and
Pixel Ear's screens on top. The page is patched in place on each update, so it stays smooth while the earbuds send
their burst of updates on connecting. See [windows/README.md](windows/README.md).

## Building

- **Android:** Android Studio or `./gradlew :app:assembleDebug` (JDK 17+, Android SDK 37.2).
- **Windows:** in `windows/`, `npm install`, `npm test` (the earbud core), `npm run dist` (Rust and Node needed).

CI builds both on every push: the Android APK, Play bundle and screenshots, and the Windows installer, each on a
draft release.

## Credits and licence

GPL-3.0 (see `LICENSE`).

The protocol was worked out by the community: [radiance-project/ear-web](https://github.com/radiance-project/ear-web),
[DaanHessen/earctl](https://github.com/DaanHessen/earctl), [maniacx/BudsLink](https://github.com/maniacx/BudsLink)
(GPL-3.0) and [yashraut362/nothing-x-mac](https://github.com/yashraut362/nothing-x-mac) (MIT; see
`windows/THIRD-PARTY-NOTICES.md`). Google Sans Flex (OFL) and Material Symbols (Apache 2.0) by Google. Nothing, Ear
and CMF are trademarks of Nothing Technology; Pixel and Google Sans are Google's.
