# Changelog

All notable user-facing changes to **DailyDiary** are documented in this file.
Each release section is automatically extracted by `.github/workflows/release.yml` when publishing a GitHub Release.

## [v1.9.0] - 2027-01-02

### New Features
- **Readable "What's New" Changelog**: View formatted release notes, version jump, and download size inside the in-app update dialog before tapping **Update Now**.
- **Post-Update Highlights**: Automatically see what changed on the first launch after an update, or tap your version row (or footer) in Settings anytime.

### Improvements
- **Automated Release Notes**: GitHub Releases now pull clean structured notes directly from `CHANGELOG.md` (with automatic fallback to GitHub's generated notes).
- **Lightweight Formatter**: Renders headings, bullet lists, and bold highlights with a tiny built-in Kotlin parser and zero third-party Markdown libraries.

### Fixes
- Safely handles blank, `null`, or auto-generated GitHub release notes containing raw comparison links and commit hashes.

## [v1.8.0] - 2027-01-01

### New Features
- **Subtle Haptic Feedback**: Unified motor haptics (`CLOCK_TICK`, `CONFIRM`, `REJECT`, `CONTEXT_CLICK`, `LONG_PRESS`, and API 30+ `GESTURE_START`/`GESTURE_END`) across moods, tags, navigation, PIN lock, trash, and backups.
- **Procedural UI Sound Effects**: Synthesizes soft warm clicks, chimes, record pops, trash thuds, and muted error pulses in code with zero bundled audio files and zero audio focus theft.
- **Feel & Sound Settings**: Independent toggles for Haptic Feedback and Sound Effects (default on) with instant preview cues when switched on.

### Improvements
- Automatically mutes UI sounds when the phone is in Silent or Vibrate mode.
- Adds an acoustic guard delay before opening the microphone so the record-start pop never leaks into voice memos.

## [v1.7.0] - 2027-01-01

### New Features
- **Import from Other Diary Apps**: Safe merge-only importer in Settings supporting **Daylio** (`.csv`), **Day One** (`.json`/`.zip` with photos & audio), **Journey** (`.zip`/`.json` with photos), **Diarium** (`.json`/`.zip` with HTML-to-text), and generic `.csv`/`.md`/`.txt` exports.
- **Preview & Duplicate Detection**: Frosted-glass Bento preview showing detected source app, entry count, date range, media found, duplicate count, and a toggle to skip or keep duplicates.

### Improvements
- Uses only Kotlin stdlib, `org.json`, and `java.util.zip` with strict Zip-Slip and archive size protections.
- Shows a live progress bar and final summary (imported, skipped, media attached) without ever overwriting existing entries.

### Fixes
- Normalizes CRLF line endings inside quoted multiline CSV notes and deduplicates Day One media references cleanly.

## [v1.6.0] - 2027-01-01

### New Features
- **Screen Privacy (`FLAG_SECURE`)**: Optional toggle in Settings to block screenshots, screen recordings, and Recent Apps previews.
- **30-Day Trash Bin**: Deleting entries now moves them to **Recently Deleted** with days remaining, **Restore**, **Delete Forever**, **Empty Trash**, and automatic 30-day expiry cleanup (photos and audio stay intact until permanently deleted).
- **Optional Password-Encrypted Backups**: Encrypt `.zip` backups as `.ddbackup` using built-in `PBKDF2WithHmacSHA256` + `AES/GCM/NoPadding`, with auto-detect restore for `.ddbackup`, `.zip`, and legacy `.json`.

### Improvements
- Non-destructive Room v5 → v6 migration preserving all existing entries and media.

## [v1.5.0] - 2027-01-01

### New Features
- **Multi-Photo Attachments**: Attach up to 3 compressed photos (max 1600px, JPEG 80%) per entry via Android's Photo Picker without storage permissions.
- **Speech Dictation & Voice Memos**: Append dictated speech via `RecognizerIntent` and record/play M4A/AAC voice memos inline with a live timer and scrub bar.
- **ZIP Media Backup & Restore**: Exports entries and attached media in a single `.zip` archive while keeping legacy v1.2–v1.4 plain `.json` restore compatible.

### Improvements
- Non-destructive Room v4 → v5 migration for audio memo metadata.

## [v1.4.1] - 2027-01-01

### Improvements
- Enabled R8 minification, resource shrinking, and English locale filtering for release builds, shrinking the signed APK from ~13.7 MB to ~2.8 MB.
- Added explicit ProGuard keep rules for receivers, workers, backup models, and Jetpack Glance widget resources.

## [v1.4.0] - 2027-01-01

### New Features
- **Bento Home Screen Widget**: Resizable Jetpack Glance widget with privacy-safe one-tap mood logging and quick shortcut to today's entry.
- **PDF & Markdown Export**: Export a specific month, custom date range, or all entries as a paginated PDF journal or plain Markdown (`.md`) using SAF.

### Improvements
- Enforced mandatory signing certificate verification (`EXPECTED_CERT_SHA256`) in release CI.
