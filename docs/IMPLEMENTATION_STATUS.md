# Implementation status

## v0.5.0 — Network traffic monitoring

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
- Live device-wide CPU usage estimate from aggregate /proc/stat counters, refreshed every 3 seconds while the dashboard is open
- Room database with battery sample and charging session tables
- Battery snapshots persisted locally every 60 seconds while the app is active
- WorkManager periodic battery sampling while the app is not visible (15-minute minimum interval; Android may defer runs)
- Manifest power-connected and power-disconnected receiver records charging transitions while the activity is closed
- Background worker and receiver share the same Room history database
- Device-wide network byte counters collected with Android TrafficStats while the app is active and by the periodic background worker
- Mobile data receive/send totals and estimated Wi-Fi/other-interface totals shown in the dashboard
- Network counter snapshots persisted in Room; database migration from version 1 to 2 preserves existing battery history
- Difference between the two latest samples shown when counters are supported and have not reset
- Penggunaan tab displays a bar chart of total receive + send traffic between consecutive network samples, based on up to 60 recent snapshots
- Charging sessions opened/closed from observed charging-state changes
- Riwayat tab displays recent charging sessions and battery percentages
- Riwayat tab displays a battery-level line chart based on up to 120 recent battery samples
- GitHub Actions workflow for debug APK builds

Limitations:
- Background sampling uses WorkManager and is best-effort: Android controls execution timing and periodic work has a minimum 15-minute interval.
- Force-stop, some vendor battery optimizers, and device shutdown can delay or prevent background work until the app is opened again.
- A charging session already in progress when the app first opens starts being tracked from the first observed sample, not the true physical plug-in time.
- Battery samples are stored locally; cloud sync is not implemented.
- Battery temperature may be unavailable on some devices.
- Network counters are device-wide totals since boot, not this app's own traffic. They reset after reboot; interval differences are omitted when a counter is unsupported or has reset.
- The Wi-Fi/other-interface estimate is total device traffic minus mobile traffic, so VPNs and additional interfaces may affect the classification. Android may return unsupported counters on some devices.
- RAM and storage values are system-level estimates/readings and may differ from vendor utilities.

Not implemented yet:
- Boot-time reconciliation and robust recovery for sessions interrupted by shutdown
- Per-app network breakdown (device-wide TrafficStats does not provide per-app attribution)
- Per-app usage statistics and usage-access permission flow
- Screen on/off and unlock history
- Per-process CPU attribution (the current CPU figure is device-wide)
- CPU history background sampling while the app is closed (current CPU history sampling runs while the dashboard is open)
- Battery usage charts, home-screen widgets and notifications
- Production-ready separate character illustrations, launcher icon and splash artwork

## Asset integration note

The checked-in asset archive contains two composite concept boards and documentation. These are reference material, not individual production-ready images. Future clean character illustrations, launcher icons and splash artwork should be exported as separate resources under app/src/main/res.

## Validation

The code and workflow updates are committed to the private GitHub repository. GitHub Actions is being used to verify the Android build. A successful GitHub Actions build and physical-device test are required before calling this version release-ready.
