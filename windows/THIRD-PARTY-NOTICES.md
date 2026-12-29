# Third-party notices

## Nothing X for Mac and Windows

Pixel Ear for Windows is built on [Nothing X for Mac and Windows](https://github.com/yashraut362/nothing-x-mac) by
Yash Raut: the app shell and Bluetooth transport (`src-tauri/src/bridge`, `src-tauri/src/platform`,
`src-tauri/src/login_item.rs`) and the earbud core (`web/core`, `web/platform/bluetooth-bridge.js`), with Pixel Ear's
changes marked in the code. Its licence:

> MIT License
>
> Copyright (c) Yash Raut
>
> Permission is hereby granted, free of charge, to any person obtaining a copy of this software and associated
> documentation files (the "Software"), to deal in the Software without restriction, including without limitation the
> rights to use, copy, modify, merge, publish, distribute, sublicense, and/or sell copies of the Software, and to permit
> persons to whom the Software is furnished to do so, subject to the following conditions:
>
> The above copyright notice and this permission notice shall be included in all copies or substantial portions of the
> Software.
>
> THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR IMPLIED, INCLUDING BUT NOT LIMITED TO THE
> WARRANTIES OF MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE AUTHORS OR
> COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR
> OTHERWISE, ARISING FROM, OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.

## Nothing X for Windows

Pixel Ear for Windows 0.2's keyboard shortcuts, app profiles, foreground-app watcher, stereo lock (turning off the
earbuds' Hands-Free service) and reconnect after sleep follow [Nothing X for Windows](https://github.com/itsraatul/nothing-x-windows)
by Raatul (`src-tauri/src/pc.rs`, `web/core/pc-features.js`, rewritten for Pixel Ear). Its licence:

> MIT License
>
> Copyright (c) Yash Raut (Nothing X Mac portions)
> Copyright (c) 2026 Raatul (Windows project contributions)
>
> Permission is hereby granted, free of charge, to any person obtaining a copy
> of this software and associated documentation files (the "Software"), to deal
> in the Software without restriction, including without limitation the rights
> to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
> copies of the Software, and to permit persons to whom the Software is
> furnished to do so, subject to the following conditions:
>
> The above copyright notice and this permission notice shall be included in all
> copies or substantial portions of the Software.
>
> THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
> IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
> FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
> AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
> LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
> OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
> SOFTWARE.

## QR Code Generator for JavaScript

`web/core/qrcode.js`, by Kazuhiko Arase (as bundled in Nothing X for Windows): MIT License, Copyright (c) 2009
Kazuhiko Arase. "QR Code" is a registered trademark of DENSO WAVE INCORPORATED.

## Google Sans Flex

`web/fonts/`: SIL Open Font License 1.1 (see `web/fonts/GoogleSansFlex-LICENSE.txt`).

## Material Symbols

`web/ui-icons.js`: Apache License 2.0, Google.
