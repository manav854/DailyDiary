# Changelog

All notable user-facing changes to **DailyDiary** are documented in this file.
Each release section is automatically extracted by `.github/workflows/release.yml` when publishing a GitHub Release.

## [v1.13.0] - 2027-01-02

### Improvements
- **Subtle Glass Lighting & Specular Borders**: Upgraded frosted-glass Bento cards and pill surfaces with delicate `1.dp` vertical gradient borders (brighter top edge fading softly toward the bottom) tuned for both dark and light themes.
- **Ambient Mood Wash (Today Screen)**: Added a soft, low-opacity top background glow on the Today screen that smoothly crossfades to match the selected mood color (or theme accent when none is selected) without hurting contrast.
- **Tactile Micro-Animations & Tabular Numerals**: Added GPU-accelerated spring press-scale feedback (`~0.97f`) across mood orbs, Bento pills, and primary action buttons, smooth `animateContentSize` transitions on collapsible Bento cards, and tabular numerals (`tnum`) on live voice-memo timers, audio scrub timestamps, streak counters, goal/stats numbers, and calendar day cells.
- **Floating Bottom Bar Fade Scrim**: Added a subtle non-interactive vertical gradient fade behind the floating bottom navigation pill so scrolling cards glide underneath smoothly without cutting off abruptly or intercepting touches.
- **Polished Empty States**: Unified empty states across Calendar (empty day and zero search/filter results with a quick **Clear filters** button), Trash Bin, Goals, and Stats (plus Mood Trend chart) with theme-tinted circular icon badges, concise copy, and primary actions.

## [v1.12.0] - 2027-01-02

### New Features
- **Complete 4-Widget Suite (Jetpack Glance)**:
  - **Quick Mood Bar (4×1, resizable to 4×2)**: Upgraded existing widget using your active custom moods & colors for instant background logging without opening the app, highlighting today's logged mood alongside a quick Write shortcut.
  - **Quick Capture Dock (4×1, resizable to 2×1)**: One-tap shortcuts straight into **Write**, **Dictate**, **Voice Memo**, or **Camera Photo**.
  - **Streak & 7-Day Mood Strip (4×1)**: Shows your current writing streak plus Mon–Sun color-coded mood dots with zero private diary text exposed.
  - **Month Mini-Calendar (2×2 / 4×2)**: Compact current-month mood-dot grid; tapping opens the Entries tab.
- **Widget Theme Setting**: Choose **Match App Theme** (default) or **Material You (Wallpaper)** (Android 12+, with automatic fallback on older versions) in Settings; switching immediately refreshes all active widgets.
- **Zero-Friction Write-Only Quick Capture (App Lock Safe)**: Tapping any Quick Capture shortcut while App Lock is enabled opens a dedicated **blank** Write-Only composer (no unlock required) that never loads existing entries, photos, audio, timeline, search, settings, or bottom navigation. Tapping **Open Full App** immediately triggers the PIN/Biometric lock gate, and opening the app normally or via Streak/Calendar widgets remains locked.

### Fixes
- **Fixed Quick Mood Widget Logging (`ActionCallback`)**: Hardened ProGuard/R8 keep rules for all Glance widgets, receivers, `ActionCallback` implementations, and `ActionParameters` keys; moved custom-mood resolution and error handling into `logQuickMood(...)` on `Dispatchers.IO`; refreshed all 4 widgets immediately after Room insert before running optional local backup.
- **Automatic Live Widget Refreshes**: All placed widgets now refresh whenever entries are saved/edited/trashed/restored/expired, custom moods are created/edited/archived/deleted/reset, app theme mode changes, or the widget theme changes.

## [v1.11.3] - 2027-01-02

### Fixes
- **Fixed Month Calendar Color & Contrast Across All Themes**: Removed the buggy `palette.glassChipFill.copy(alpha = 0.92f / 0.95f / 0.45f / 0.55f)` overrides on the Entries screen calendar (which overwrote `Color.White @ 10%` to solid bright white in dark themes and `CreamEspresso @ 6%` to near-black in light themes, plus harsh opaque grey empty tiles).
- **Theme-Aware Frosted Calendar Cell States**: Added `resolveCalendarDayCellStyle(...)` using `MaterialTheme.colorScheme` tokens (`primary`, `surfaceVariant`, `outlineVariant`, `onSurface`) with clear hierarchy for selected days (`primary @ 24%/18%` + `1.5.dp` `primary` border), Today ring (`1.25.dp` `primary`), days with entries (`primary @ 16%/12%` + subtle `outlineVariant` border + bold `onSurface`), empty days (soft translucent `surfaceVariant`), and muted borderless future days.

## [v1.11.2] - 2027-01-02

### Fixes
- **System Edge-Gesture Exclusion for Bottom Tabs**: Added `Modifier.systemGestureExclusion()` on the floating pill in `GlassFloatingNavBar` with `20.dp` horizontal outer padding so Android's left/right system back gestures never intercept taps on **Today** (far-left) or **Settings** (far-right).
- **Explicit Top Layering & Full-Height Touch Targets**: Set `Modifier.zIndex(10f)` on the floating bottom bar container (`Modifier.zIndex(0f)` on `NavHost`), gave the pill a fixed `64.dp` height where each tab spans `weight(1f).fillMaxHeight()` with `clickable` before inner padding/content, and moved the active-pill highlight strictly behind (`zIndex(0f)`) the label/icon content (`zIndex(1f)`).
- **Stateless Deterministic Tab Switching**: Removed remaining `saveState = true` / `restoreState = true` usage on top-level tabs inside `DiaryNavLogic.performTabNavigation` and aligned all 5 tab routes to clean static names (`today`, `entries`, `goals`, `stats`, `settings`).

## [v1.11.1] - 2027-01-02

### Fixes
- **Fixed "Today" Tab Not Responding (Root Cause)**: Removed the Compose-captured `currentRoute` closure from `MainActivity.kt`'s `navigateToTab` local function (whose remembered `onSelect` lambda stayed frozen at `"today"` from the initial composition) and moved tab switching into `DiaryNavLogic.performTabNavigation(navController, tab)` reading `navController.currentDestination?.route` live at tap time.
- **Full-Pill Bottom Bar Hit Target**: Moved the bouncy scale animation inside the clickable `Box` in `GlassFloatingNavBar` so unselected tabs (including **Today**) keep their full clickable area, keyed each tab by route, guarded `onSelect` with `rememberUpdatedState`, and added `Role.Tab` accessibility semantics.

## [v1.11.0] - 2027-01-02

### New Features
- **Reset Settings to Default**: Added a dedicated confirmation-gated reset in Settings that restores theme, appearance, smart reminder toggle/time (+ WorkManager sync), haptics, sound effects, Screen Privacy (`FLAG_SECURE`), and auto-backup toggle back to defaults—while keeping App Lock/PIN, Biometrics, Custom Moods, Trash, and all diary entries/media untouched.
- **Custom Moods Reset Controls**: Restore any modified built-in mood individually with the per-mood reset icon, or use **Reset All Moods to Default** (with confirmation) without deleting custom moods or breaking existing entries.
- **Selected-Date Entries View**: The Entries screen now places a clean Frosted-Glass Bento **Month Calendar** at the top with small mood-colored indicator dots, defaults to **Today** (with a quick **Today** jump pill), and shows only the selected date's entries by default—with a **Write for this day** button on empty dates.

### Improvements
- **Smart Multi-Date Search & Filter**: Entries strictly stay in single-date mode until you enter a search query or apply a mood/`#tag`/activity filter, then seamlessly switch to multi-date results and snap back to the selected date once cleared.

### Fixes
- **Fixed Bottom Nav "Today" Tab Switching**: Replaced conflicting `restoreState`/`saveState` navigation back to the start destination with `DiaryNavLogic.resolveTabNavigation` and `popBackStack`, so tapping **Today** from `Entries`, `Goals`, `Stats`, `Settings`, `Trash`, or parameterized routes always switches back immediately and updates the active pill indicator.

## [v1.10.1] - 2027-01-02

### Fixes
- **Fixed "Save to Google Drive" Crash (`SyncFailedException`)**: Wrapped `ZipOutputStream` in a non-closing buffered stream inside `BackupManager.writeBackupZip` so the underlying `FileOutputStream` stays open until `flush()` and `fd.sync()` finish before closing.
- **Safer Export Sync Handling**: Gracefully ignores `SyncFailedException` on virtual/FUSE temp paths after flushing in `BackupManager` and `ExportManager`, and routes SAF exports (`Export Backup`, `Export CSV`, `Export Markdown`, `Export PDF`) through a shared helper that flushes and closes cleanly without failing when external providers reject `fsync()`.

## [v1.10.0] - 2027-01-02

### New Features
- **Camera Capture ("Take Photo")**: Tap **Photos** in the editor to choose between **Take Photo (Camera)** and **Choose from Gallery**, powered by Android's system camera intent with zero camera permission required.
- **Unlimited Photos per Entry**: Removed the 3-photo limit across the editor, entry cards, and third-party app importers. Pick multiple photos at once and append more anytime.
- **Swipeable Multi-Photo Viewer**: Browse attached photos in smooth horizontally scrollable `LazyRow` strips with compact count pills and swipe/arrow navigation in full-screen view.
- **Unlimited Voice Memo Duration**: Removed the 2-minute auto-stop cap in `AudioMemoManager` and the editor timer, with `H:MM:SS` duration display for recordings of 60 minutes or longer.

### Improvements
- **Collapsed Activities Picker by Default**: The **"What filled your day?"** section and every activity group now start collapsed when opening the editor or switching entries, with smooth expand/collapse animations, rotating chevrons, tap haptics/sound, and compact selected badges & chip previews when collapsed.
- **Keep Screen Awake While Recording**: Automatically keeps the screen on while recording a voice memo and releases it immediately on Stop, Cancel, or leaving the screen.
- **Raised Streaming Backup Limits**: Increased per-file and archive streaming bounds for `.zip` and encrypted `.ddbackup` backups so large photo collections and long voice memos back up and restore reliably without running out of memory.
- **Safe Camera Temp Cleanup**: Temporary camera capture files inside `cacheDir/camera/` are always deleted on success, cancel, failure, and app startup.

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
