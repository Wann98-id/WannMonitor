# Implementation status

## v0.2.0 — Live device summary

Implemented:
- Android application module and manifest
- Kotlin 2.2 / Jetpack Compose / Material 3 baseline
- Package and application ID: com.wanmonitor
- Minimum Android API 29
- Dashboard layout with device metric cards
- Appearance picker with Cultivator, Dark, Light and System choices
- Appearance preference persisted locally using SharedPreferences
- Live battery percentage and charging state from the Android battery sticky intent
- Battery temperature when the device exposes the sensor value
- RAM used/total from ActivityManager.MemoryInfo
- Data-partition storage used/total from StatFs
- Dashboard refreshes the device summary every 3 seconds while the screen is active
- GitHub Actions workflow added to assemble a debug APK on pushes and pull requests

Not implemented yet:
- Battery sample history and charging-session database
- Network traffic collection and per-app network breakdown
- Per-app usage statistics and usage-access permission flow
- Screen on/off and unlock history
- CPU monitoring
- Room database, charts, widgets and notifications
- Production-ready separate character illustrations, launcher icon and splash artwork

## Data and compatibility notes

- Temperature is explicitly labelled as battery temperature, not CPU or general device temperature.
- Battery temperature may be unavailable on devices that do not expose the reading; the UI then shows an em dash.
- RAM and storage values are device-wide/system values and may differ from values shown by vendor utilities.
- No root access is required for the implemented readings.
- The app does not yet store historical samples; the current dashboard is a live snapshot.

## Asset integration note

The checked-in asset archive currently contains two composite concept boards and documentation. These are reference material, not individual production-ready images. Do not use a full concept board as a screen background or crop UI icons from it blindly. Future clean character illustrations, launcher icons and splash artwork should be exported as separate resources and added under app/src/main/res.

## Validation

The source changes and Android build workflow have been committed to the private GitHub repository. The GitHub Actions build has been triggered; its final result must be checked before claiming that the project compiles. Physical-device testing is also still required.
