# Cosmic Daily Diary

A native Android app built with **Kotlin**, **Jetpack Compose (Material 3)**, and **Room** for offline-first journaling—combining Daylio-style quick mood/activity check-ins with Kurzgesagt-inspired daily reflection prompts.

## Features (v1)
- **Today (Quick Check-in)**
  - 5 expressive mood buttons (`Rad`, `Good`, `Meh`, `Bad`, `Awful`) with spring animations
  - Multi-select activity chips (`Work`, `Sleep`, `Friends`, `Exercise`, `Gaming`, `Study`, `Music`, `Relax`)
  - Daily rotating Kurzgesagt-style reflection/gratitude prompt
  - Offline save/update to local Room database
- **Calendar & Entries**
  - Color-coded monthly mood calendar
  - Scrollable list of saved entries with delete support
- **Stats**
  - Current and best daily streak counter
  - Animated mood breakdown bar chart and top activities

## Auto-Build APK
Every push to `main` triggers the GitHub Actions workflow (`.github/workflows/build-apk.yml`), which runs `./gradlew assembleDebug` and uploads `app-debug.apk` as a downloadable artifact (`app-debug`).

## Local Build
```bash
./gradlew assembleDebug
```
The debug APK is generated at `app/build/outputs/apk/debug/app-debug.apk`.
