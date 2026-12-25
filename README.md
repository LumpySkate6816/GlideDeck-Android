# GlideDeck — Native Android Studio Project (Kotlin + Jetpack Compose)

A standalone, true-black AMOLED remote trackpad and customizable keyboard app built natively in **Kotlin** and **Jetpack Compose**.

## Build Your APK in Android Studio
1. Unzip this folder somewhere on your computer.
2. Open **Android Studio** (Ladybug / Meerkat or newer).
3. Click **Open** and choose the `GlideDeck-Android` folder.
4. Wait for Gradle to sync (uses AGP 8.7.3, Kotlin 2.0.21, Compose BOM 2024.12.01, Java 17).
5. Connect your Android phone with USB Debugging (or choose an emulator), or go to:
   **Build → Build Bundle(s) / APK(s) → Build APK(s)**.
6. Install the generated APK from `app/build/outputs/apk/debug/app-debug.apk`.

## Pairing With Your Computer
- Default relay URL is pre-configured to: `ws://192.168.1.100:8765`
- Default pairing room code is pre-configured to: `357655`
- You can change both anytime inside the app by tapping the **Pair** button in the top bar.
- On your computer, either open GlideDeck's **Live Receiver** view in a browser, or run the downloaded **Python (`glidedeck_agent.py`)** companion script with `pip install websockets pyautogui` for real OS cursor and keyboard control.

## Included Features
- **Multi-touch AMOLED trackpad**: smooth acceleration, tap-to-click, double-tap, two-finger scroll, pinch zoom, right-edge thumb scroll strip, drag lock, touch ripples, and native Android haptics.
- **Customizable keyboard with modifier latches**: tap `Ctrl` / `Alt` / `Cmd` / `Shift` once to **Arm**, double-tap to **Lock**, tap again to clear; quick text compose bar; toggleable `F1–F12` row and arrow pad; `ABC` / `SYM` layers; quick macro strip.
- **Custom macro builder & layouts**: create, edit, duplicate, and delete layouts and multi-step macros (chords, text snippets, delays).
- **AMOLED theme customizer**: Pure Black (`#000000`), Carbon Matte, Graphite, and Studio Light presets, custom accent swatches, corner radius, border style, press glow, haptics, and trackpad tuning—all saved locally on your phone.
