# Implementation status

## v0.4.0 — Background battery history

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
- Battery snapshots persisted locally every 60 seconds while the app is active
- WorkManager periodic battery sampling while the app is not visible (15-minute minimum interval; Android may defer runs)
- Manifest power-connected and power-disconnected receiver records charging transitions while the activity is closed
- Background worker and receiver share the same Room history database
- Charging sessions opened/closed from observed charging-state changes
- Riwayat tab displays recent charging sessions and battery percentages
- GitHub Actions workflow for debug APK builds

Limitations:
- Background sampling uses WorkManager and is best-effort: Android controls execution timing and periodic work has a minimum 15-minute interval.
- Force-stop, some vendor battery optimizers, and device shutdown can delay or prevent background work until the app is opened again.
- A charging session already in progress when the app first opens starts being tracked from the first observed sample, not the true physical plug-in time.
- Battery samples are stored locally; cloud sync is not implemented.
- Battery temperature may be unavailable on some devices.
- RAM and storage values are system-level estimates/readings and may differ from vendor utilities.

Not implemented yet:
- Boot-time reconciliation and robust recovery for sessions interrupted by shutdown
- Network traffic collection and per-app network breakdown
- Per-app usage statistics and usage-access permission flow
- Screen on/off and unlock history
- CPU monitoring
- Usage charts, home-screen widgets and notifications
- Production-ready separate character illustrations, launcher icon and splash artwork

## Asset integration note

The checked-in asset archive contains two composite concept boards and documentation. These are reference material, not individual production-ready images. Future clean character illustrations, launcher icons and splash artwork should be exported as separate resources under app/src/main/res.

## Validation

The code and workflow updates are committed to the private GitHub repository. GitHub Actions is being used to verify the Android build. A successful GitHub Actions build and physical-device test are required before calling this version release-ready.
