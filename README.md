# DailyDiary

**DailyDiary** (`v1.1.2`) is an offline-first native Android journaling app built with **Kotlin**, **Jetpack Compose (Material 3)**, and **Room**—combining Daylio-style quick mood & activity check-ins with Kurzgesagt-inspired daily reflection prompts, Apple-style frosted glass Bento cards, a 3-way theme switcher, and Khatabook-style Auto Backup + Google Drive SAF sync.

## Download
Install the latest signed `app-release.apk` directly from the [GitHub Releases](../../releases) page.

## What's New in v1.1.2
- Full QA & bug-fix pass: hardened Room migrations (removed destructive fallback), atomic backups + SAF I/O safety (10 MB cap, cancellation-safe), salted `PBKDF2WithHmacSHA256` PIN hashing, monochrome notification icon & reboot/time-change rescheduling, WCAG AA contrast across all 3 themes (including API 26–30 light fallback), 360dp layout fixes, and 50 JVM unit tests.

## Highlights from v1.1.x
- **3-Way Theme Switcher** (quick-toggle pill in the Home header + full selector in Settings, persisted locally with smooth animated transitions):
  - **Warm Cream Minimal**: Soft warm paper `#FBF8F1`, off-white frosted cards (`#FFFFFF` at 70%), deep espresso text (`#231F20`), muted terracotta & sage accents.
  - **Deep AMOLED Dark**: True black `#000000`, dark frosted glass cards (`#16161C` at 45%), crisp white text, vibrant glowing accents.
  - **Material You (Dynamic)**: Android 12+ `dynamicDarkColorScheme` / `dynamicLightColorScheme` from your wallpaper, with **System / Dark / Light** brightness modes.
- **Visual Overhaul (Apple Frosted Glass & Dynamic Mood Aura)**:
  - Slowly drifting blurred ambient color orbs behind the UI (`Modifier.blur` / `RenderEffect` on Android 12+ for silky 120Hz performance) shifting softly with your selected mood.
  - Asymmetric frosted glass Bento cards (`24dp`–`28dp` rounded corners, translucent fills, crisp `1dp` light-catching gradient borders).
  - Expressive editorial Hero Header (date + time-of-day greeting, glowing Streak Flame pill, Theme Switcher pill, green `Auto-Backup On` badge).
  - Tactile 5-mood orb picker with bouncy spring animations (`Spring.DampingRatioMediumBouncy`) and subtle haptic feedback.
  - Sleek floating frosted-glass pill dock with glowing active icons.
- **Google Drive & Khatabook-Style Auto Backup**:
  - **Android Auto Backup** (`allowBackup="true"`, `backup_rules.xml`, `data_extraction_rules.xml`) for Room database, preferences, and local backups.
  - Silent local JSON snapshot updated automatically on every save/edit/delete, with a 1-tap **Restore Backup** button and live green status pill (`Auto-Backup On • Saved just now`).
  - **Backup to Google Drive** and **Restore from Google Drive** buttons in Settings using Android's Storage Access Framework (`ACTION_CREATE_DOCUMENT` / `ACTION_OPEN_DOCUMENT`).

## Core Features
- Multiple timestamped entries per day with **Edit** and **Delete**.
- Built-in grouped activities (**Health**, **Social**, **Work**, **Hobbies**) + **custom activity chips** with emojis.
- 36 Kurzgesagt-style guided reflection prompts with animated **Shuffle**.
- Color-coded monthly mood **Calendar** with multi-entry count badges & tap-to-filter view.
- **Stats & Insights**: Streak counters, smooth `7D`/`30D` Mood Trend Line Chart, Year in Pixels / Monthly Heatmap toggle, animated mood breakdown bars, and Top Activities by Mood.
- **Privacy & Reminders**: Daily notification reminders (surviving reboot), optional SHA-256 hashed 4-digit PIN lock, and JSON Share/Export/Restore.

## Releases
Pushing a version tag like `v1.1.0` (or triggering *Actions → Release Signed APK*) runs `.github/workflows/release.yml`, builds a signed `app-release.apk`, and publishes a GitHub Release automatically.
