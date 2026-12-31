# Implementation status

## v0.1.0 — UI foundation

Implemented:
- Android application module and manifest
- Kotlin 2.2 / Jetpack Compose / Material 3 baseline
- Package and application ID: com.wanmonitor
- Minimum Android API 29
- Dashboard layout with device metric cards
- Appearance picker with Cultivator, Dark, Light and System choices
- Appearance preference persisted locally using SharedPreferences

Not implemented yet:
- Live battery and charging history
- Network traffic collection
- Per-app usage statistics
- Screen on/off and unlock history
- RAM, storage and temperature data adapters
- Room database, charts, widgets and notifications

## Asset integration note

The checked-in asset archive currently contains two composite concept boards and documentation. These are reference material, not individual production-ready images. Do not use a full concept board as a screen background or crop UI icons from it blindly. Future clean character illustrations, launcher icons and splash artwork should be exported as separate resources and added under app/src/main/res.

## Validation

This initial source baseline has been committed to GitHub. It has not yet been compiled with Android Gradle Plugin or tested on a physical device. Build verification remains a required next step in an Android Studio environment with JDK 17 and Android SDK 36.
