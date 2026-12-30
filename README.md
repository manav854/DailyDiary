# DailyDiary

**DailyDiary** is an offline-first native Android journaling app built with **Kotlin**, **Jetpack Compose (Material 3)**, and **Room**—combining Daylio-style quick mood & activity check-ins with Kurzgesagt-inspired daily reflection prompts.

## Download
Install the latest signed `app-release.apk` directly from the [GitHub Releases](../../releases) page.

## Features
- **Quick Mood Check-ins (Multiple Entries/Day)**
  - 5 expressive, bouncy mood buttons with dynamic theme tinting:
    - **Rad** (Coral / Gold) · **Good** (Mint Green) · **Meh** (Sky Blue) · **Bad** (Warm Purple) · **Awful** (Crimson)
  - Timestamped entries — log as many moments per day as you like, with full **Edit** and **Delete** support.
- **Grouped & Custom Activities**
  - Built-in activity chips organized into **Health**, **Social**, **Work**, and **Hobbies**.
  - Create your own **custom activity chips** with emojis and assign them to any group.
- **Kurzgesagt-Style Guided Reflection**
  - 36 thoughtful curiosity, perspective, and gratitude prompts with an animated **Shuffle Prompt** button.
- **Calendar & Timeline**
  - Color-coded monthly mood calendar with multi-entry count badges and tap-to-filter date view.
- **Stats & Insights**
  - Current & longest daily streak counter and average mood summary.
  - Smooth **Mood Trend Line Chart** (`7D` / `30D`).
  - **Year in Pixels** & **Monthly Mood Heatmap** toggle.
  - Animated mood breakdown bars with percentages.
  - **Top Activities by Mood** insights & most logged activities.
- **Settings & Privacy**
  - **Daily Reminder** notifications with customizable time (survives device reboot).
  - Optional **4-Digit PIN Lock** (SHA-256 hashed) with animated keypad screen.
  - **JSON Export, Share & Import** offline backup and restore.
  - **Custom Activities Manager**.

## Design
- Rich **AMOLED dark charcoal** background (`#121218`) with warm elevated cards (`#1E1E28`), rounded corners, subtle borders, and smooth Jetpack Compose animations.
- 100% offline local storage using Room SQLite database—your entries stay private on your device.

## Builds & Releases
- **Debug CI** (`.github/workflows/build-apk.yml`): Builds `app-debug.apk` on every push to `main`.
- **Signed Releases** (`.github/workflows/release.yml`): Pushing a version tag like `v1.0.0` (or triggering manually via *Actions → Release Signed APK*) builds a signed `app-release.apk` and automatically publishes a GitHub Release with the APK attached.
  - *Optional:* Add repository secrets (`KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`) to sign with your permanent keystore. If not configured, the workflow auto-generates a release keystore so builds work out of the box.

## Build Locally
```bash
./gradlew assembleDebug
```
The APK is generated at `app/build/outputs/apk/debug/app-debug.apk`.
