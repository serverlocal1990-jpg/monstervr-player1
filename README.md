# IrisVR Player

IrisVR Player is a clean, free, open-source Android VR video player built for a **Redmi Note 9 Pro Max** paired with an **Irusu MonsterVR** headset.

It is an original project (no closed-source code copied or reverse-engineered).

## What it includes

- Hardcoded default headset profile: `DefaultHeadsets.IRUSU_MONSTER_VR` (tunable FOV, IPD, barrel distortion k1/k2, screen scale, vertical-flip flags)
- Opens straight into VR defaults (no setup wizard)
- AndroidX Media3 (ExoPlayer) playback for local files and network streams, including HLS (`.m3u8`)
- Library tabs: **Media**, **Folders**, **Playlists**, **Servers**
- VR **2-Eye / 2D** toggle
- One-tap **gyroscope recenter**

## What it intentionally omits

- No app/screen lock
- No subscriptions or paywalls
- No in-app web browser
- No `CAMERA` permission and no QR headset scanner

## Build (cloud / GitHub Actions)

The workflow at `.github/workflows/build-apk.yml` builds a debug APK with JDK 21 and the Gradle wrapper:

```bash
./gradlew assembleDebug --no-daemon
```

## Local project notes

- Package: `com.irisvr.player`
- Min SDK: 26 (Android 8.0)
- Target/compile SDK: 35
