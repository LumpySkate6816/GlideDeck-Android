# GlideDeck Android

A fast, low-latency, AMOLED **wireless trackpad, live keyboard, and macro deck** client for Android built with Kotlin, Jetpack Compose, Material 3, OkHttp WebSockets, and a binary UDP motion fast-path.

> **Current Version:** `v1.1.0`
> **Package:** `com.lumpyskate.glidedeck`  [GlideDeck-Windows](https://github.com/LumpySkate6816/GlideDeck-Windows)

---

## Screenshots

| Trackpad | Keyboard | Macros | Settings |
| :---: | :---: | :---: | :---: |
| <img src="media/trackpad.png" width="190" alt="GlideDeck Trackpad" /> | <img src="media/keyboard.png" width="190" alt="GlideDeck Keyboard" /> | <img src="media/macros.png" width="190" alt="GlideDeck Macros" /> | <img src="media/settings.png" width="190" alt="GlideDeck Settings" /> |

<p align="center">
  <img src="media/landscape.png" width="560" alt="GlideDeck Trackpad Landscape" />
</p>

---

## Features

### Full-Width AMOLED Trackpad
- **1:1 Pointer Control:** Adjustable pointer speed (`0.5x–3.5x`), optional cursor acceleration, touch ripples, and native Android haptic feedback.
- **Tap-and-Hold Drag (or Instant 0ms Tap):** Tap and quickly hold anywhere on the trackpad to grab and drag windows, tabs, or text selections (`110ms` fast window), or toggle **Tap-then-hold drag** off in Settings for `0ms` instant tap-to-click (and drag anytime with the **Left Click** button).
- **Multi-Touch Gestures:** Tap to click, double-tap to double-click, two-finger tap to right-click, three-finger tap to middle-click, two-finger vertical/horizontal scrolling (Natural or Classic) with lift anti-teleport protection, and pinch-to-zoom.
- **Live Keyboard Drawer (`Keys`):** Opens on demand or automatically when tapping an editable text field on your Windows PC. Unselecting **Keys** or closing the drawer immediately hides the Android soft keyboard, and you can toggle **Auto: On/Off** anytime even while a Windows text field is active.

### Predictive Back & Adaptive Landscape Mode
- **Default Trackpad Home & Predictive Back:** Launches directly on the **Trackpad** tab. Switching tabs and using Android's system back gesture smoothly animates back to **Trackpad** (or dismisses the live keyboard drawer first) via native `PredictiveBackHandler`.
- **Full Landscape Support & Zero-Reset Rotation:** Automatically switches to a slim `72dp` left rail (housing the compact connection badge and tabs) and an edge-aligned full-height trackpad + button deck in landscape, while an `AndroidViewModel` preserves your live WebSocket/UDP connection, tab, modifiers, and state seamlessly across rotations.

### Quality-of-Life Features
- **Keep Screen Awake:** Optional `FLAG_KEEP_SCREEN_ON` toggle so the screen stays on during active desktop control.
- **Auto-Connect on Launch:** Automatically reconnects to your last saved local `ws://` PC host on startup.
- **Live Ping Pill:** Displays your live LAN latency (`ms`) right inside the top connection badge.

### Customizable Keyboard & Modifier Latches
- **3-State Modifier Latches:** Tap `Ctrl`, `Alt`, `Cmd`, or `Shift` once to **Arm** (applies to the next key), double-tap to **Lock** across multiple keys, or tap again to clear.
- **Live Typing Bar:** Stream keystrokes directly to the PC alongside toggleable `F1–F12` function keys, arrow/navigation cluster, `ABC` / `SYM` layers, and an inline quick-macro strip.

### Macro Studio & Deck Layouts
- **Multiple Layouts:** Organize dedicated macro profiles and switch between them on the fly.
- **Multi-Step Macros:** Build sequences mixing keyboard shortcuts/chords, typed text snippets, and millisecond delays, all stored locally on your device.

### Settings, Themes & About
- **AMOLED Themes:** `AMOLED Black` (`#000000`), `Carbon Matte`, `Graphite`, and `Studio Light` presets plus custom accent swatches.
- **Tactile Controls:** Live key state preview (`Default`, `Armed`, `Locked`), key corner radius (`0dp–24dp`), key border styles (`Hairline`, `Crisp`, `Accent`, `None`), haptic feedback toggle, keep-screen-awake, auto-connect, and full trackpad tuning.
- **About Card:** Version badge, MIT License info, and direct link to this repository.

### Low-Latency Networking
- **Local Wi-Fi Fast-Path:** Connects directly to `ws://<PC-IP>:8765` over local Wi-Fi (no pairing code required on LAN; optional 6-digit room codes supported for `wss://` relay rooms).
- **Ordered 9-Byte UDP Motion Thread:** Routes pointer moves and scrolls over UDP (`:8766`) from a dedicated ordered coalescing thread alongside a `WifiManager.WifiLock` (`WIFI_MODE_FULL_LOW_LATENCY`) to prevent Wi-Fi sleep bursts and cursor teleporting.

---

## Requirements & Tech Stack

- **Android:** `minSdk = 26` (Android 8.0+) / `compileSdk = 35` / `targetSdk = 35`
- **Language / UI:** Kotlin `2.0.21`, Jetpack Compose (BOM `2024.12.01`), Material 3, Material Icons Extended, `PredictiveBackHandler`
- **Build Tools:** Android Gradle Plugin `8.7.3`, Gradle `8.10.2`, Java `17`
- **Networking:** OkHttp `4.12.0` (WebSockets) + `java.net.DatagramSocket` (binary UDP motion channel)
- **Persistence:** `SharedPreferences` + `AndroidViewModel` so live sessions survive screen rotation cleanly

---

## Project Setup

### 1. Source Files
All Kotlin sources live under `app/src/main/java/com/lumpyskate/glidedeck/`:

| File | Role |
| --- | --- |
| `MainActivity.kt` | Single-activity Compose shell, `DeckViewModel`, predictive back navigation, portrait/landscape navigation shell |
| `model/Models.kt` | Tabs, modifier latches, theme/trackpad configs, and macro models |
| `data/PreferencesStore.kt` | Local JSON persistence via `SharedPreferences` |
| `network/RemoteSocketClient.kt` | WebSocket client, auto-reconnect, low-latency Wi-Fi lock, and ordered UDP sender thread |
| `ui/theme/GlideDeckTheme.kt` | AMOLED/Light color tokens and Material 3 theme provider |
| `ui/components/LiveKeyboardBar.kt` | Native `EditText` IME bridge with instant focus-clear & keyboard dismissal |
| `ui/components/PairingDialog.kt` | LAN WebSocket URL & room pairing dialog |
| `ui/screens/TrackpadScreen.kt` | Adaptive portrait/landscape trackpad, tap-hold drag, 3-finger middle click, mouse buttons, and keyboard drawer |
| `ui/screens/KeyboardScreen.kt` | Latched-modifier keyboard, `ABC`/`SYM` layers, `F1–F12`, and nav cluster |
| `ui/screens/MacrosScreen.kt` | Multi-step macro & responsive grid layout editor |
| `ui/screens/SettingsScreen.kt` | Themes, key styling, trackpad tuning, QOL toggles, and About GlideDeck section |

### 2. Dependencies (`gradle/libs.versions.toml` & `app/build.gradle.kts`)
- `androidx.activity:activity-compose`
- `androidx.compose:compose-bom:2024.12.01` (`ui`, `material3`, `material-icons-extended`)
- `com.squareup.okhttp3:okhttp:4.12.0`
- `org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0`

### 3. `AndroidManifest.xml` Permissions
Required permissions declared above `<application>`:

```xml
<uses-permission android:name="android.permission.INTERNET" />
<uses-permission android:name="android.permission.ACCESS_NETWORK_STATE" />
<uses-permission android:name="android.permission.ACCESS_WIFI_STATE" />
<uses-permission android:name="android.permission.WAKE_LOCK" />
<uses-permission android:name="android.permission.VIBRATE" />
```

> `android:usesCleartextTraffic="true"` is enabled so the app can connect to `ws://<PC-IP>:8765` on your local Wi-Fi network.

### 4. Build in Android Studio
1. Clone or unzip `GlideDeck-Android`.
2. Open the folder in **Android Studio** (Ladybug or newer) and let Gradle sync.
3. Connect an Android device via USB Debugging (or choose an emulator) and run **Build > Build Bundle(s) / APK(s) > Build APK(s)**, or click **Run**.

---

## Usage Quick Start

1. **Start the PC Host:** Launch the native **[GlideDeck Windows Host](https://github.com/LumpySkate6816/GlideDeck-Windows)** on your PC and note the `ws://<PC-IP>:8765` address.
2. **Pair on Wi-Fi:** Tap **Pair** in the top bar, enter your PC's `ws://` URL, and tap **Connect** (no room code required on local Wi-Fi).
3. **Navigate & Drag:** Slide to move, tap to click, two-finger scroll or pinch to zoom, and **tap-then-quickly-hold** (or hold **Left Click**) to drag windows smoothly.
4. **Type Live:** Tap **Keys** on the trackpad (or click any Windows text input with **Auto: On**) to open your phone keyboard and stream every keystroke live.

---

## Changelog Highlights

- **v1.1.0**
  - Launched directly on the **Trackpad** tab with native Android **Predictive Back** animations back to Trackpad (or closing the live keyboard drawer first)
  - Full **Landscape mode** with a slim `72dp` left rail, full-height aligned trackpad + button deck, and `AndroidViewModel` state persistence across screen rotations
  - Removed 4-sided tab bar borders for cleaner hairline dividers across portrait and landscape
  - Snappier left click: tightened tap-then-hold drag wait to `110ms` and added a **Tap-then-hold drag** toggle in Settings for optional `0ms` instant tap-to-click
  - Improved **Keys** keyboard drawer dismissal when unselected, plus an inline **Auto / Manual** focus popup toggle
  - Added three-finger tap **Middle Click**, **Keep screen awake**, **Auto-connect on launch**, live **ping (`ms`)** pill, and **Settings** + **About** section
- **v1.0.0**
  - Initial AMOLED trackpad, 3-state latched modifier keyboard, Macro Studio layouts, ordered 9-byte UDP motion fast-path, and MIT open-source release

---

## License

GlideDeck Android is open-source software licensed under the **MIT License**. See [`LICENSE`](./LICENSE) for details.

## Repositories

- **Android Client:** https://github.com/LumpySkate6816/GlideDeck-Android
- **Windows Host:** https://github.com/LumpySkate6816/GlideDeck-Windows
