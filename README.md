# DailyDiary

**DailyDiary** (`v1.2.2`, `applicationId: com.manav.dailydiary`) is an offline-first native Android journaling app built with **Kotlin**, **Jetpack Compose (Material 3)**, and **Room**—combining Daylio's complete mood, activity, goals, and analytics toolkit with Kurzgesagt-inspired daily reflection prompts, Apple-style frosted glass Bento cards, a 3-way theme switcher, and Khatabook-style Auto Backup + Google Drive backup/restore.

## Download
Install the latest signed `app-release.apk` directly from the [GitHub Releases](../../releases) page.

## What's New in v1.2.2
- **Locked Application ID (`com.manav.dailydiary`)**: Unified across both `debug` and `release` builds (no `.debug` suffix) with strictly incrementing `versionCode` (`6`) so future signed APKs update in place instead of installing duplicates.
- **Hardened Consistent Release Signing**: `.github/workflows/release.yml` validates all four GitHub Secrets (`KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`) with `keytool` and fails loudly on partial configuration; if no secrets are configured yet, it emits a warning and falls back to a temporary keystore so CI builds stay green.
- **Report a Bug in Settings**: Opens GitHub Issues directly with your App Version (`versionName` & `versionCode`), Android Version, Device Model, and a `"Steps to reproduce:"` template pre-filled.
- **Fixed Google Drive Backup & Restore Flow**:
  - **Save to Google Drive** (primary): Exports all Room tables (entries, moods, activities, goals, reminders) to `cacheDir/shared_backups/DailyDiary_Backup_YYYY-MM-DD.json` via `FileProvider` and opens the Android Share Sheet (`Intent.ACTION_SEND` + `FLAG_GRANT_READ_URI_PERMISSION`) so you can tap **Drive** and save to any folder.
  - **Export File**: Uses `ActivityResultContracts.CreateDocument("application/json")`.
  - **Restore from Backup**: Uses `ActivityResultContracts.OpenDocument()` with `["application/json", "*/*"]` so Drive JSON backups are always selectable.
  - Clear Toast + in-app banner feedback on every success or error (never fails silently).

## Highlights from v1.2.0
- **Customizable Moods**: Add, edit, rename, recolor, pick icons for, and archive moods in Settings while keeping existing mood history intact.
- **Collapsible Grouped Activities (6 groups, 24 defaults)**: **Health**, **Sleep**, **Social**, **Work**, **Hobbies**, and **Chores** with add, edit, archive/restore, and delete.
- **Rich Entries, Photos & Templates**: Up to 4 local EXIF-oriented compressed photo attachments per entry + 4 writing templates (**Cosmic Prompt**, **3-Thing Gratitude**, **Morning Intention**, **Night Reflection**).
- **Search & Filter**: Filter Entries by keyword, mood, activity, or date.
- **Goals & Habit Tracker**: Dedicated **Goals** tab with daily/weekly targets, circular progress rings, streaks, and 1-tap quick-log checkboxes.
- **Daylio-Level Stats & Insights**: Interactive 12×31 **Year in Pixels** grid, Monthly Heatmap, `7D`/`30D`/`Mo` Mood Trend Chart, **Activity–Mood Correlation**, Activity Frequency bars, and **9 Milestone Badges**.
- **Privacy, Multi-Reminders & Export**: AndroidX `BiometricPrompt` + salted `PBKDF2WithHmacSHA256` 4-digit PIN lock, multiple daily reminders (surviving reboot), and PDF/CSV export alongside JSON backup.

## Persistent Release Signing Setup (Recommended for In-Place Updates)
> One-time note: `v1.2.2` switched `applicationId` from `com.cosmic.dailydiary` to `com.manav.dailydiary` so future releases can update in place. Export a JSON backup from any older `com.cosmic.dailydiary` build before switching to `com.manav.dailydiary`.

To ensure every GitHub Release APK can update your installed app without uninstalling:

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
3. **Add these 4 repository secrets** in **GitHub → Settings → Secrets and variables → Actions**:
   - `KEYSTORE_BASE64` — the single-line base64 string from step 2
   - `KEYSTORE_PASSWORD` — your keystore password
   - `KEY_ALIAS` — e.g. `dailydiary`
   - `KEY_PASSWORD` — your key password
4. **If secrets are not added yet:** `.github/workflows/release.yml` still succeeds by falling back to a temporary auto-signed keystore (with a workflow warning), though Android will require uninstalling/reinstalling between temp-signed releases. Setting all 4 secrets switches builds permanently to consistent in-place signing.

## Releases
Pushing a version tag like `v1.2.2` (or triggering *Actions → Release Signed APK*) runs `.github/workflows/release.yml`, builds a signed `app-release.apk`, and publishes a GitHub Release automatically.
