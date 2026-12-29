# StrikeCam 3D

**StrikeCam 3D** is an Android 3D gun camera simulator and AR tactical multiplayer app built with Kotlin and Jetpack Compose.

> **Safety Notice:** StrikeCam 3D is strictly a virtual entertainment simulator. All weapons, attachments, optics, grenades, and AR effects are purely digital simulations.

## Direct Debug APK Download

After the GitHub Actions workflow finishes building on `main`, download the latest debug APK directly:

- https://github.com/battlegrid20-web/3D-reality-simulator-/releases/latest/download/app-debug.apk

## Key Features

- **Ultra-Realistic Real-Steel 3D Arsenal:** Procedural 3D weapons with brushed-steel PBR shading, specular highlights, sapphire-coated optics, muzzle flashes, shell ejection, recoil kickback, and modular attachments (optic, suppressor, vertical grip, extended magazine).
- **Camera Mode & AR Mode:** On-device live camera background preview with gyroscope aiming, iron-sight/ADS transitions, and AR target calibration. No photos, videos, or camera frames are recorded or uploaded.
- **Online Multiplayer Rooms:** Create or join shareable 6-character room codes, real-time hit/HP sync, respawn loop, toggleable Hit Debug overlay, off-screen opponent radar arrows with distance in meters, ribbed 3D grenades with volumetric smoke plumes, and Final Kill slow-motion highlights with MVP summaries.
- **Live Events & Leaderboards:** **Range / Global** leaderboard with your personal best rank card alongside live event rankings and rewards.
- **Bot Arena & Progression:** Practice range, Bot Arena, daily rewards, achievements, and a 100% free-to-play model with virtual coins only (no real-money purchases, payment gateways, or cash-outs).
- **Kid- & Family-Safe Play:** Preset tactical quick-chat emotes only (no free-text public chat).
- **Private Admin Controls:** Event creation, leaderboard resets, and room management are strictly restricted and completely hidden from all non-admin players.

## Requirements & Tech Stack

- **Language:** Kotlin `2.4.21`
- **UI:** Jetpack Compose + Material 3 (`sensorLandscape`)
- **Build System:** AGP `9.1.1` / Gradle `9.3.1` / Temurin Java `17+`
- **SDK:** `minSdk 24` • `targetSdk 37` • `compileSdk 37`
- **Key Libraries:** CameraX, Room, Coil, Coroutines, Credential Manager, Unity Ads SDK

## Building Locally

1. Ensure **Java 17+** and **Gradle 9.3.1** (or Android SDK API 37) are installed.
2. Copy `.env.example` to `.env` if you want to supply local environment keys.
3. Generate a temporary debug keystore if `./debug.keystore` is not present:
   ```bash
   keytool -genkeypair -keystore ./debug.keystore -storepass android -alias androiddebugkey -keypass android -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Android Debug,O=Android,C=US"
   ```
4. Build the debug APK:
   ```bash
   gradle :app:assembleDebug --stacktrace --no-daemon
   ```
5. Find the APK at:
   ```text
   app/build/outputs/apk/debug/app-debug.apk
   ```

## Automated CI/CD (GitHub Actions)

Every push to `main` (or manual `workflow_dispatch`) triggers `.github/workflows/build-apk.yml`, which:

1. Verifies Temurin Java 17+ and installs Gradle `9.3.1`.
2. Creates a temporary `./debug.keystore` if missing (never committed or uploaded).
3. Compiles `app/build/outputs/apk/debug/app-debug.apk`.
4. Uploads the backup artifact `app-debug-apk`.
5. Publishes `app-debug.apk` to the latest GitHub Release.

## Privacy Policy

- [Official Privacy Policy](https://privacy-policy-apps-game33.blogspot.com/2026/12/privacy-policy-live-camera-tactical.html)
