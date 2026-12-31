# Implementation status

## v0.3.0 — Battery history foundation

Implemented:
- Android application module and manifest
- Kotlin 2.2 / Jetpack Compose / Material 3 baseline
- Package and application ID: com.wanmonitor
- Minimum Android API 29
- Dashboard layout with device metric cards
- Appearance picker with Cultivator, Dark, Light and System choices
- Appearance preference persisted locally using SharedPreferences
- Live battery percentage and charging state from Android battery data
- Battery temperature when the device exposes the sensor value
- RAM used/total from ActivityManager.MemoryInfo
- Data-partition storage used/total from StatFs
- Room database with battery sample and charging session tables
- Battery snapshots persisted locally every 60 seconds while the app process is active
- Charging sessions opened/closed from observed charging-state changes
- Riwayat tab displays recent charging sessions and battery percentages
- GitHub Actions workflow for debug APK builds

Limitations:
- History collection currently runs while the app process is active; it is not yet a guaranteed background monitor.
- A charging session already in progress when the app first opens starts being tracked from the first observed sample, not the true physical plug-in time.
- Battery samples are stored locally; cloud sync is not implemented.
- Battery temperature may be unavailable on some devices.
- RAM and storage values are system-level estimates/readings and may differ from vendor utilities.

Not implemented yet:
- Guaranteed background charging event collection and battery-session recovery
- Network traffic collection and per-app network breakdown
- Per-app usage statistics and usage-access permission flow
- Screen on/off and unlock history
- CPU monitoring
- Usage charts, home-screen widgets and notifications
- Production-ready separate character illustrations, launcher icon and splash artwork

## Asset integration note

The checked-in asset archive contains two composite concept boards and documentation. These are reference material, not individual production-ready images. Future clean character illustrations, launcher icons and splash artwork should be exported as separate resources under app/src/main/res.

## Validation

The code and workflow updates are committed to the private GitHub repository. GitHub Actions is being used to verify the Android build. A successful build and physical-device test are required before calling this version release-ready.
