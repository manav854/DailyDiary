# Cosmic Daily Diary (v2.0)

A native Android app built with **Kotlin**, **Jetpack Compose (Material 3)**, and **Room** for offline-first journaling—combining Daylio-style quick check-ins with Kurzgesagt-inspired curiosity & gratitude prompts.

## Design
- **AMOLED Dark Charcoal Theme**: Deep `#121218` background, elevated `#1E1E28` cards, crisp rounded surfaces, and subtle borders.
- **Dynamic Mood Color Coding**: Selecting a mood smoothly tints the entire UI accent palette:
  - **Rad** → Coral / Gold (`#FF8C42` / `#FFD166`)
  - **Good** → Mint Green (`#38D39F`)
  - **Meh** → Sky Blue (`#4EA8DE`)
  - **Bad** → Warm Purple (`#A663CC`)
  - **Awful** → Crimson (`#EF476F`)

## Features
- **Today (Multiple Entries per Day)**
  - Bouncy 5-mood selector with cosmic status badges
  - Grouped activity chips (**Health**, **Social**, **Work**, **Hobbies**) with emojis
  - **Custom Activities**: Add your own emoji activity chips to any group (saved offline in Room)
  - **Guided Reflection**: 36 Kurzgesagt-style prompts with an animated **Shuffle** button
  - **Today's Moments**: Log multiple timestamped entries per day, with **Edit** and **Delete**
- **Calendar & Timeline**
  - Color-coded monthly mood calendar with multi-entry count badges
  - Tap any day to filter entries, with **Edit** and **Delete** confirmation on every card
- **Stats & Insights**
  - Current & longest streak counter + average mood & days logged
  - Smooth **Mood Trend Line Chart** (`7D` / `30D` Bezier curve)
  - **Year in Pixels** & **Monthly Heatmap** toggle
  - Animated mood breakdown bars with percentages
  - **Top Activities by Mood** insights & most logged activities
- **Settings**
  - **Daily Reminder** notifications (with customizable time & boot reschedule)
  - **4-Digit PIN Lock** (SHA-256 hashed, keypad screen with shake animation)
  - **JSON Export / Share / Import** offline backup using Android Storage Access Framework
  - **Custom Activities Manager**

## Auto-Build APK
Every push to `main` runs `.github/workflows/build-apk.yml` (`./gradlew assembleDebug`) and uploads `app-debug.apk` as a downloadable artifact (`app-debug`).
