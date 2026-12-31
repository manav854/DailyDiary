# DailyDiary

**DailyDiary** (`v1.2.0`) is an offline-first native Android journaling app built with **Kotlin**, **Jetpack Compose (Material 3)**, and **Room**—combining Daylio's complete mood, activity, goals, and analytics toolkit with Kurzgesagt-inspired daily reflection prompts, Apple-style frosted glass Bento cards, a 3-way theme switcher, and Khatabook-style Auto Backup + Google Drive SAF sync.

## Download
Install the latest signed `app-release.apk` directly from the [GitHub Releases](../../releases) page.

> **Upgrade note:** Automated GitHub Release builds without configured signing secrets use a fresh temporary keystore. Always export a JSON backup from Settings before uninstalling an older APK to install a newer auto-signed build.

## What's New in v1.2.0
- **Customizable Moods**: Add, edit, rename, recolor, pick icons for, and archive moods in Settings while keeping existing mood history intact.
- **Collapsible Grouped Activities (6 groups, 24 defaults)**: Organized into **Health**, **Sleep**, **Social**, **Work**, **Hobbies**, and **Chores** with full add, edit, archive/restore, and delete support.
- **Rich Entries & Photo Attachments**: Attach up to 4 local photos per entry (EXIF-oriented, compressed JPEG copies saved privately in app storage with thumbnail strip & full-screen viewer) backed up via Android Auto Backup.
- **Writing Templates**: Quick-select **Cosmic Prompt**, **3-Thing Gratitude**, **Morning Intention**, or **Night Reflection** (with Append/Replace confirmation when a note already has text).
- **Search & Filter**: Filter Entries by keyword (note, prompt, mood, or activity label), mood chip, activity chip, or calendar date.
- **Goals & Habit Tracker (new Goals tab)**: Daily or weekly targets linked to any activity with animated circular progress rings, completion streaks, 1-tap quick-log checkboxes, edit, and archive.
- **Daylio-Level Stats & Insights**:
  - Full interactive **12 × 31 Year in Pixels** grid + Monthly Heatmap (tap any pixel/day to inspect).
  - **Activity–Mood Correlation** ("Mood Boosters" vs. "Lower Moods" with stacked positive/neutral/negative bars and delta from average).
  - **`7D` / `30D` / `Mo` Mood Trend Line Chart** and **Activity Frequency** bars.
  - **9 Milestone Badges** (First Spark, 7-Day Orbit, Lunar Cycle, Stargazer, Cosmic Chronicler, Supernova Author, Self-Aware, Visual Memory, Habit Builder).
- **Privacy, Multi-Reminders & Export**:
  - **Biometric Unlock** (`AndroidX BiometricPrompt`) + salted `PBKDF2WithHmacSHA256` 4-digit PIN lock.
  - **Multiple customizable daily reminders** (survive reboot & time changes, with automatic migration of legacy single reminders).
  - **PDF & CSV Export** via SAF alongside existing Google Drive JSON backup, Share, and 1-tap Auto-Backup Restore.
- **Clean Room Migration (`v2 → v3`)**: Adds `custom_moods`, `goals`, `reminders`, and new entry/activity columns with zero destructive fallback and v3 backward-compatible JSON backup/restore.

## Themes & Visual Design
- **3-Way Theme Switcher** (quick-toggle pill in the Home header + full selector in Settings):
  - **Warm Cream Minimal**: Soft warm paper `#FBF8F1`, off-white frosted cards, deep espresso text, muted terracotta & sage accents.
  - **Deep AMOLED Dark**: True black `#000000`, dark frosted glass cards, crisp white text, vibrant glowing accents.
  - **Material You (Dynamic)**: Android 12+ wallpaper-based `dynamicDarkColorScheme` / `dynamicLightColorScheme` with **System / Dark / Light** brightness modes.
- **Apple Frosted Glass & Dynamic Mood Aura**: Drifting blurred ambient color orbs shifting with your selected mood, translucent Bento cards with `1dp` light-catching gradient borders, bouncy mood orbs with haptics, and a floating 5-tab glass pill dock (**Today**, **Entries**, **Goals**, **Stats**, **Settings**).

## Releases
Pushing a version tag like `v1.2.0` (or triggering *Actions → Release Signed APK*) runs `.github/workflows/release.yml`, builds a signed `app-release.apk`, and publishes a GitHub Release automatically.
