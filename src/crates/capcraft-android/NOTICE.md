# Motionx for Android: notices and licences

**Motionx** is created by **Veyrion** (`https://github.com/VeyrionOS/Motionx-apk`).

Motionx is free software: you can redistribute it and/or modify it under the terms of the GNU
Affero General Public License, version 3 or (at your option) any later version, as published by
the Free Software Foundation (`LICENSE`). It is a modified work built on the open-source Concat
engine (Jareer Abdullah and Concat contributors, AGPL-3.0-or-later) and incorporates portions of
the prior AGPL-3.0-or-later Android wrapper. Required third-party notices for the engine are
preserved in `THIRD_PARTY_NOTICES.md`.

Motionx operates strictly offline: the Android `INTERNET` permission is removed and runtime model
downloads are disabled.

Motionx is an independent application by Veyrion and is not affiliated with, endorsed by, or
connected to ByteDance or CapCut.

## Third-party components in the Android app

| Component | Licence | Use |
|---|---|---|
| Lucide icons (Lucide Contributors, portions Cole Bemis / Feather) | ISC (`LICENSE-lucide.txt`) | interface icons as vector paths |
| Material Symbols (Google) | Apache-2.0 (`LICENSE-material-symbols.txt`) | filled interface icons as vector paths |
| Motionx launcher icon | Copyright (c) 2026 Veyrion | original Motionx geometric emblem |
| Kotlin standard library and coroutines (JetBrains) | Apache-2.0 | Android application code |
| AndroidX, Jetpack Compose, Material 3 (Google) | Apache-2.0 | user interface |
| JNA (Java Native Access) | Apache-2.0 | Kotlin-to-native bridge |
| UniFFI (Mozilla) | MPL-2.0 | generated Kotlin bindings |
| `gif` and `png` crates (image-rs contributors) | MIT OR Apache-2.0 | GIF exports and freeze-frame stills |
| sherpa-onnx (Xiaomi Corporation, k2-fsa) | Apache-2.0 | local offline speech-enhancement runtime |

Optional local models (speech recognition, text-to-speech voices, background removal, picture
enhancement, and GTCRN voice isolation by Xiaobin Rong and contributors, MIT) are **not**
downloaded over the Internet by Motionx; their original upstream licences are preserved in
`THIRD_PARTY_NOTICES.md`.
