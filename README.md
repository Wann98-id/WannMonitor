# Wann Monitor

Android device monitoring app. Package: `com.wanmonitor`.

## Current baseline (v0.1.0)

- Kotlin + Jetpack Compose + Material 3
- Minimum Android: 10 (API 29)
- Appearance selector: **Cultivator**, **Dark**, **Light**, **System**
- Appearance choice is saved locally on the device
- Initial dashboard with battery, temperature, RAM, storage and network summary cards
- Monitoring values not yet connected to device APIs; unavailable values are shown as dashes or clearly identified placeholders

## Visual identity

The optional Cultivator appearance follows the Donghua/Xianxia female cultivator concept in [WannMonitor_Assets_v1.zip](./WannMonitor_Assets_v1.zip). The archive contains concept boards and visual guidance, not individually exported production icons or character images. Functional controls, text, and data visualizations are rendered natively in Compose.

## Build

Open the repository in Android Studio with JDK 17 and Android SDK 36 installed, sync Gradle, then run the `app` configuration.

## Roadmap

1. Battery and charging session collection
2. Network usage statistics and permission flow
3. Screen/app usage statistics with Usage Access
4. Device memory, storage and temperature
5. Local database, history, charts and widgets

Some Android statistics require explicit special access in system settings and vary by device manufacturer. No monitoring permission is requested until its feature is implemented.
