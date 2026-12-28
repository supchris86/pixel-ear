# Pixel Ear

A companion app for **Nothing earbuds** on Android, designed like the rest of a Pixel: Material 3 Expressive,
colours from your wallpaper, Google Sans, wavy battery rings, connected button groups, a Quick Settings tile and a
home screen widget.

Built and tuned for **Nothing Ear (3)** and **Nothing Ear (3a)**. Other Nothing and CMF earbuds connect too, with
the controls they nearly all share.

> Pixel Ear is an independent app. It isn't made by or affiliated with Nothing Technology or Google.

## Features

| | Ear (3) | Ear (3a) |
| --- | --- | --- |
| Battery: left, right, case (charging shown) | ✓ | ✓ |
| Noise control: Off, Transparency, Noise cancelling (Adaptive, High, Mid, Low) | ✓ | ✓ |
| Personalised ANC | ✓ | |
| Equaliser presets: Balanced, More bass, More treble, Voice | ✓ | ✓ |
| Custom EQ (bass, mid, treble ±6 dB) with a live curve | ✓ | ✓ |
| Ultra Bass with level | ✓ | |
| Spatial audio | ✓ | ✓ |
| Controls: double, triple, hold, double-hold pinches per earbud; noise control cycle (pick 2 or 3 modes) | ✓ | ✓ |
| Case button (Talk / Super Mic, voice assistant) | ✓ | |
| Pinch both earbuds | | ✓ |
| Find my earbuds (left / right) | ✓ | ✓ |
| Ear tip fit test | ✓ | ✓ |
| Low lag mode, in-ear detection | ✓ | ✓ |
| Dual connection, with the other devices listed (connect / disconnect them) | ✓ | ✓ |
| Firmware version and serial number | ✓ | ✓ |
| Quick Settings tile: tap to step Off → Transparency → Noise cancelling; shows battery | ✓ | ✓ |
| Home screen widget: battery of both earbuds and the case | ✓ | ✓ |

Features that need a Nothing phone (Essential Space, the news reader, recording) are shown only as labels if the
earbuds already have them set.

**Not yet:** firmware updates (Nothing X still does those: a failed update can leave earbuds unusable, and the
update protocol hasn't been documented), Advanced EQ profile editing, Super Mic / walkie-talkie / call
transparency switches and the LDAC (high quality audio) switch. Their commands aren't known yet.

## Pixel Ear for Windows

The same app on your PC, in `windows/`: see [windows/README.md](windows/README.md).

## How it works

The earbuds have a control channel next to the audio: an RFCOMM socket (service
`aeac4a03-dff5-498f-843a-34487cf133eb`). Pixel Ear opens it while the app, the tile or the widget needs it and closes
it 15 seconds after, because only one app can use it at a time (close Nothing X while using Pixel Ear).

Each message is `55 60 01`, a 16-bit command, a 16-bit length, a sequence number, the payload and a CRC-16/MODBUS.
`app/src/main/java/.../protocol` has the framing (`Frame.kt`), the commands (`EarProtocol.kt`), what each model
supports (`EarModel.kt`, from Nothing X's own model list), the parser (`EarState.kt`) and every request
(`EarRequests.kt`). `ProtocolTest` checks them against real packet shapes, including Ear (3)'s default controls.

When Nothing earbuds connect, Pixel Ear reads their battery for a moment so the widget and tile are current.

## Building

Android Studio or `./gradlew :app:assembleDebug` (JDK 17+, Android SDK 37.2). CI builds on every push, runs the
tests, renders every screen with demo earbuds (`ScreensTest`) and puts the APK, the Play bundle and the screenshots on
a draft release.

To look around without earbuds: About → Demo.

## Credits and licence

GPL-3.0 (see `LICENSE`).

The protocol was worked out by the community: [radiance-project/ear-web](https://github.com/radiance-project/ear-web),
[DaanHessen/earctl](https://github.com/DaanHessen/earctl) and [maniacx/BudsLink](https://github.com/maniacx/BudsLink)
(GPL-3.0), whose command table and model data Pixel Ear follows. Nothing, Ear and CMF are trademarks of Nothing
Technology; Pixel and Google Sans are Google's.
