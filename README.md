# DailyDiary

**DailyDiary** (`v1.4.0`, `applicationId: com.manav.dailydiary`) is an offline-first native Android journaling app built with **Kotlin**, **Jetpack Compose (Material 3)**, and **Room**—combining Daylio's complete mood, activity, goals, and analytics toolkit with Kurzgesagt-inspired daily reflection prompts, Apple-style frosted glass Bento cards, a 3-way theme switcher, a resizable Jetpack Glance home screen widget, Khatabook-style Auto Backup + Google Drive backup/restore, PDF/Markdown journal export, and an in-app GitHub Releases auto-updater.

## Download
Install the latest signed `app-release.apk` directly from the [GitHub Releases](../../releases) page.

## What's New in v1.4.0
- **Frosted-Glass Bento Home Screen Widget (Jetpack Glance)**:
  - Resizable responsive layouts (Compact, Medium 4×2, Large 4×3) matching Warm Cream Minimal, Deep AMOLED Dark, and Material You wallpaper themes.
  - One-tap quick mood logging (Rad, Good, Meh, Bad, Awful), today's logged mood state + streak, and a direct shortcut to open/write today's entry.
  - Privacy-safe by design: private diary text, prompts, tags, and photos are never shown on the home screen, and launching the app always enforces PIN/biometric app lock when enabled.
- **PDF & Markdown Export (by Date Range)**:
  - New **Export Entries** dialog in Settings lets you choose **All Entries**, a **Specific Month**, or a **Custom Date Range** with live entry counts.
  - Export as a clean, paginated A4 **PDF Journal** (date headers, mood stripes, activities, `#tags`, prompts, reflections) or plain **Markdown (`.md`)** via Android Storage Access Framework (`ACTION_CREATE_DOCUMENT`) or the `FileProvider` Share Sheet—no legacy storage permissions required.

## What's New in v1.3.0
- **Full-Text Search & `#Tags`**:
  - Add optional `#tags` via quick suggestion chips, a custom `+ Tag` input, or directly inline in your reflection (auto-parsed on save).
  - Non-destructive Room migration (`v3 → v4`) adds `tagsCsv` without touching existing entries; Google Drive JSON backup/restore (`v4`) includes `tagsCsv` and stays backward-compatible with older v1.x–v1.2.x backups.
  - Filter Entries in the Calendar tab by keyword (note, prompt, tags, mood, activity), `#tag` chips (or tap any `#tag` pill on a card), and mood.
- **"On This Day" Bento Card**:
  - Frosted-glass Bento card on the Home screen surfaces entries from **1 year ago** and **1 month ago** (automatically hidden when none exist), with pager controls for multiple memories.
  - Tap the card to revisit the full entry (mood, reflection, activities, `#tags`, photos) and optionally jump straight into editing.
- **Smart Daily Reminder (WorkManager)**:
  - Toggle and customize your daily reminder time with a Material 3 TimePicker in Settings.
  - Checks Room before firing: if an entry dated today already exists, the reminder is skipped silently and tomorrow's check is scheduled.
  - Handles Android 13+ `POST_NOTIFICATIONS` runtime permission cleanly with a direct **Open Settings** action if denied.

## What's New in v1.2.4
- **In-App Auto Update Checker & Downloader**:
  - Silently checks GitHub Releases once per app launch (semantic version comparison on `Dispatchers.IO`; never crashes or shows errors offline) and adds a manual **Check for Updates** button in Settings showing your current version.
  - Downloads release APKs in-app with live download progress (MB & percentage), Cancel support, **Retry**, and **Download in Browser** fallback.
  - Uses `REQUEST_INSTALL_PACKAGES` and `<cache-path name="updates" path="updates/" />` via `FileProvider`, prompts for the Android 8+ "Install unknown apps" permission when needed (auto-launching the installer on return), and cleans up old cached APKs on startup.
- **Fixed JSON Backup Restore ("Restoration failed")**:
  - Annotated all backup DTOs and Room entities with `@Keep` and added comprehensive ProGuard/R8 keep rules in `app/proguard-rules.pro`.
  - Made `BackupManager.importFromJson` lenient across UTF-8 BOMs, top-level entry arrays, unknown keys, `null`/missing fields, hex color strings, ISO-8601 timestamps, numeric booleans, and legacy field aliases (`mood`, `activities`, `text`/`content`, `timestamp`).
  - Reads `content://` URIs cleanly on `Dispatchers.IO` via `bufferedReader(Charsets.UTF_8).use { it.readText() }`.
  - Runs Room restoration atomically inside `database.withTransaction` using `OnConflictStrategy.REPLACE` (with reminder rescheduling safely isolated outside the transaction).
  - Replaces generic restore failure toasts with a scrollable **Restore Failed** `AlertDialog` showing the exact exception message and a **Copy Error** button.

## Highlights from v1.2.x
- **Locked Application ID (`com.manav.dailydiary`)**: Unified across `debug` and `release` builds with no `.debug` suffix and strictly incrementing `versionCode`.
- **Report a Bug in Settings**: Opens GitHub Issues pre-filled with App Version (`versionName` & `versionCode`), Android Version, Device Model, and `"Steps to reproduce:"`.
- **Google Drive Backup & Restore**: Primary **Save to Google Drive** button (`FileProvider` + `Intent.ACTION_SEND` Share Sheet), **Export File** (`CreateDocument("application/json")`), and **Restore from Backup** (`OpenDocument()` with `["application/json", "*/*"]`).
- **Complete Daylio + Kurzgesagt Toolkit**: Customizable moods, 6 collapsible activity groups (24 defaults), local photo attachments (up to 4 per entry), 4 writing templates, Search & Filter, Goals & Habit Tracker tab, 12×31 Year in Pixels, Activity–Mood Correlation, 9 Milestone Badges, Biometric + PBKDF2 PIN lock, multiple daily reminders, and PDF/CSV export.

## Persistent Release Signing Setup (Recommended for In-Place Updates)
> One-time note: Switching from older `com.cosmic.dailydiary` builds to `com.manav.dailydiary` requires exporting a JSON backup first and restoring it inside the new app.

To ensure every GitHub Release APK updates your installed app in place:

1. **Generate a persistent keystore locally** (keep this `.jks` file and passwords backed up safely—do **not** commit it to the repo):
   ```bash
   keytool -genkeypair -v \
     -keystore dailydiary-release.jks \
     -alias dailydiary \
     -keyalg RSA -keysize 2048 -validity 10000
   ```
2. **Base64-encode the keystore:**
   - macOS / Linux: `base64 -w 0 dailydiary-release.jks` (macOS: `base64 -i dailydiary-release.jks | tr -d '\n'`)
   - Windows (PowerShell): `[Convert]::ToBase64String([IO.File]::ReadAllBytes("dailydiary-release.jks"))`
3. **Add all 5 required repository secrets** in **GitHub → Settings → Secrets and variables → Actions**:
   - `KEYSTORE_BASE64` — the single-line base64 string from step 2
   - `KEYSTORE_PASSWORD` — your keystore password
   - `KEY_ALIAS` — e.g. `dailydiary`
   - `KEY_PASSWORD` — your key password
   - `EXPECTED_CERT_SHA256` — 64-character uppercase hex SHA-256 fingerprint of your signing certificate (`keytool -list -v -keystore dailydiary-release.jks -alias dailydiary`, colons/spaces removed) to block accidental key swaps.
4. **Fail-closed safety:** If any of the 5 required secrets are missing, tag-triggered release builds **fail closed** instead of publishing an untrusted or unpinned release to the in-app auto-updater. For non-release smoke tests before secrets are configured, run *Actions → Release Signed APK* manually with `allow_ephemeral_signing=true`—this signs with a random masked password, uploads the APK as a workflow artifact only, and **skips** publishing a GitHub Release.

## Releases
Pushing a semantic version tag like `v1.4.0` (or triggering *Actions → Release Signed APK* once all 5 signing secrets are configured) runs `.github/workflows/release.yml`, verifies the keystore and APK signature (`apksigner` + `aapt2`), generates `app-release.apk.sha256`, and publishes the GitHub Release automatically.
