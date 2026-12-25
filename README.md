# GlideDeck Android

A fast, low-latency, AMOLED **wireless trackpad, live keyboard, and macro deck** client for Android built with Kotlin, Jetpack Compose, Material 3, OkHttp WebSockets, and a binary UDP motion fast-path.

> **Current Version:** `v1.0.0`
> **Package:** `com.lumpyskate.glidedeck` [GlideDeck-Windows](https://github.com/LumpySkate6816/GlideDeck-Windows)

---

## Features

### Full-Width AMOLED Trackpad
- **1:1 Pointer Control:** Adjustable pointer speed (`0.5x–3.5x`), optional cursor acceleration, touch ripples, and native Android haptic feedback.
- **Tap-and-Hold Drag:** Tap and quickly hold anywhere on the trackpad to grab and drag windows, tabs, sliders, or text selections—or hold the dedicated **Left Click** button directly.
- **Multi-Touch Gestures:** Tap to click, double-tap to double-click, two-finger tap to right-click, two-finger vertical/horizontal scrolling (Natural or Classic) with lift anti-teleport protection, and pinch-to-zoom.
- **Live Keyboard Drawer (`Keys`):** Opens on demand or automatically when tapping an editable text field on your Windows PC (toggleable via **Auto: On/Off**), streaming every character, Backspace, and Enter keystroke live.

### Customizable Keyboard & Modifier Latches
- **3-State Modifier Latches:** Tap `Ctrl`, `Alt`, `Cmd`, or `Shift` once to **Arm** (applies to the next key), double-tap to **Lock** across multiple keys, or tap again to clear.
- **Live Typing Bar:** Stream keystrokes directly to the PC alongside toggleable `F1–F12` function keys, arrow/navigation cluster, `ABC` / `SYM` layers, and an inline quick-macro strip.

### Macro Studio & Deck Layouts
- **Multiple Layouts:** Organize dedicated macro profiles and switch between them on the fly.
- **Multi-Step Macros:** Build sequences mixing keyboard shortcuts/chords, typed text snippets, and millisecond delays, all stored locally on your device.

### Settings, Themes & About
- **AMOLED Themes:** `AMOLED Black` (`#000000`), `Carbon Matte`, `Graphite`, and `Studio Light` presets plus custom accent swatches.
- **Tactile Controls:** Live key state preview (`Default`, `Armed`, `Locked`), key corner radius (`0dp–24dp`), key border styles (`Hairline`, `Crisp`, `Accent`, `None`), haptic feedback toggle, and full trackpad tuning.
- **About Card:** Version badge, MIT License info, and direct link to this repository.

### Low-Latency Networking
- **Local Wi-Fi Fast-Path:** Connects directly to `ws://<PC-IP>:8765` over local Wi-Fi (no pairing code required on LAN; optional 6-digit room codes supported for `wss://` relay URLs).
- **Ordered 9-Byte UDP Motion Thread:** Routes pointer moves and scrolls over UDP (`:8766`) from a dedicated ordered coalescing thread alongside a `WifiManager.WifiLock` (`WIFI_MODE_FULL_LOW_LATENCY`) to prevent Wi-Fi sleep bursts and cursor teleporting.

---

## Requirements & Tech Stack

- **Android:** `minSdk = 26` (Android 8.0+) / `compileSdk = 35` / `targetSdk = 35`
- **Language / UI:** Kotlin `2.0.21`, Jetpack Compose (BOM `2024.12.01`), Material 3, Material Icons Extended
- **Build Tools:** Android Gradle Plugin `8.7.3`, Gradle `8.10.2`, Java `17`
- **Networking:** OkHttp `4.12.0` (WebSockets) + `java.net.DatagramSocket` (binary UDP motion channel)
- **Persistence:** `SharedPreferences` local JSON storage for themes, trackpad tuning, server URL, and macro layouts

---

## Project Setup

### 1. Source Files
All Kotlin sources live under `app/src/main/java/com/lumpyskate/glidedeck/`:

| File | Role |
| --- | --- |
| `MainActivity.kt` | Single-activity Compose shell, top pairing bar, and bottom navigation |
| `model/Models.kt` | Tabs, modifier latches, theme/trackpad configs, and macro models |
| `data/PreferencesStore.kt` | Local JSON persistence via `SharedPreferences` |
| `network/RemoteSocketClient.kt` | WebSocket client, auto-reconnect, low-latency Wi-Fi lock, and ordered UDP sender thread |
| `ui/theme/GlideDeckTheme.kt` | AMOLED/Light color tokens and Material 3 theme provider |
| `ui/components/LiveKeyboardBar.kt` | Native `EditText` IME bridge for zero-lag per-keystroke live typing |
| `ui/components/PairingDialog.kt` | LAN WebSocket URL & room pairing dialog |
| `ui/screens/TrackpadScreen.kt` | Multi-touch trackpad, tap-hold drag, mouse buttons, and live keyboard drawer |
| `ui/screens/KeyboardScreen.kt` | Latched-modifier keyboard, `ABC`/`SYM` layers, `F1–F12`, and nav cluster |
| `ui/screens/MacrosScreen.kt` | Multi-step macro & layout editor |
| `ui/screens/SettingsScreen.kt` | Themes, key styling, trackpad tuning, and About GlideDeck section |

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

## License

GlideDeck Android is open-source software licensed under the **MIT License**. See [`LICENSE`](./LICENSE) for details.

## Repositories

- **Android Client:** https://github.com/LumpySkate6816/GlideDeck-Android
- **Windows Host:** https://github.com/LumpySkate6816/GlideDeck-Windows
