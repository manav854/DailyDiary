package com.cosmic.dailydiary.data

import android.content.Context
import android.content.SharedPreferences
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Locale
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

enum class AppThemeStyle(val shortLabel: String, val displayName: String, val subtitle: String) {
    WARM_CREAM("Cream", "Warm Cream Minimal", "Warm paper #FBF8F1 · Terracotta & sage"),
    AMOLED_DARK("AMOLED", "Deep AMOLED Dark", "True black #000000 · Vibrant glow"),
    MATERIAL_YOU("Dynamic", "Material You", "Adapts to your Android 12+ wallpaper");

    fun next(): AppThemeStyle = when (this) {
        MATERIAL_YOU -> WARM_CREAM
        WARM_CREAM -> AMOLED_DARK
        AMOLED_DARK -> MATERIAL_YOU
    }

    companion object {
        fun fromName(name: String?): AppThemeStyle =
            entries.firstOrNull { it.name.equals(name?.trim(), ignoreCase = true) } ?: MATERIAL_YOU
    }
}

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    DARK("Dark"),
    LIGHT("Light");

    companion object {
        fun fromName(name: String?): ThemeMode =
            entries.firstOrNull { it.name.equals(name?.trim(), ignoreCase = true) } ?: SYSTEM
    }
}

enum class WidgetThemeMode(val label: String, val subtitle: String) {
    MATCH_APP("Match App Theme", "Uses your active DailyDiary dark or light Bento colors"),
    MATERIAL_YOU("Material You (Wallpaper)", "Adapts to your Android 12+ wallpaper colors");

    companion object {
        fun fromName(name: String?): WidgetThemeMode =
            entries.firstOrNull { it.name.equals(name?.trim(), ignoreCase = true) } ?: MATCH_APP
    }
}

class PreferencesManager(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var themeStyle: AppThemeStyle
        get() = AppThemeStyle.fromName(prefs.getString(KEY_THEME_STYLE, AppThemeStyle.MATERIAL_YOU.name))
        set(value) = prefs.edit().putString(KEY_THEME_STYLE, value.name).apply()

    var themeMode: ThemeMode
        get() = ThemeMode.fromName(prefs.getString(KEY_THEME_MODE, ThemeMode.SYSTEM.name))
        set(value) = prefs.edit().putString(KEY_THEME_MODE, value.name).apply()

    var widgetThemeMode: WidgetThemeMode
        get() = WidgetThemeMode.fromName(prefs.getString(KEY_WIDGET_THEME_MODE, WidgetThemeMode.MATCH_APP.name))
        set(value) = prefs.edit().putString(KEY_WIDGET_THEME_MODE, value.name).apply()

    var autoBackupEnabled: Boolean
        get() = prefs.getBoolean(KEY_AUTO_BACKUP_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_AUTO_BACKUP_ENABLED, value).apply()

    var lastBackupTimestamp: Long
        get() = prefs.getLong(KEY_LAST_BACKUP_TS, 0L).coerceAtLeast(0L)
        set(value) = prefs.edit().putLong(KEY_LAST_BACKUP_TS, value.coerceAtLeast(0L)).apply()

    var lastBackupEntryCount: Int
        get() = prefs.getInt(KEY_LAST_BACKUP_COUNT, 0).coerceAtLeast(0)
        set(value) = prefs.edit().putInt(KEY_LAST_BACKUP_COUNT, value.coerceAtLeast(0)).apply()

    var defaultActivitiesSeeded: Boolean
        get() = prefs.getBoolean(KEY_DEFAULT_ACTIVITIES_SEEDED, false)
        set(value) = prefs.edit().putBoolean(KEY_DEFAULT_ACTIVITIES_SEEDED, value).apply()

    var defaultMoodsSeeded: Boolean
        get() = prefs.getBoolean(KEY_DEFAULT_MOODS_SEEDED, false)
        set(value) = prefs.edit().putBoolean(KEY_DEFAULT_MOODS_SEEDED, value).apply()

    var legacyReminderMigrated: Boolean
        get() = prefs.getBoolean(KEY_LEGACY_REMINDER_MIGRATED, false)
        set(value) = prefs.edit().putBoolean(KEY_LEGACY_REMINDER_MIGRATED, value).apply()

    var biometricEnabled: Boolean
        get() = prefs.getBoolean(KEY_BIOMETRIC_ENABLED, false)
        set(value) = prefs.edit().putBoolean(KEY_BIOMETRIC_ENABLED, value).apply()

    var screenPrivacyEnabled: Boolean
        get() = prefs.getBoolean(KEY_SCREEN_PRIVACY_ENABLED, false)
        set(value) = prefs.edit().putBoolean(KEY_SCREEN_PRIVACY_ENABLED, value).apply()

    var hapticsEnabled: Boolean
        get() = prefs.getBoolean(KEY_HAPTICS_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_HAPTICS_ENABLED, value).apply()

    var soundEffectsEnabled: Boolean
        get() = prefs.getBoolean(KEY_SOUND_EFFECTS_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_SOUND_EFFECTS_ENABLED, value).apply()

    var lastSeenVersionCode: Int
        get() = prefs.getInt(KEY_LAST_SEEN_VERSION_CODE, 0).coerceAtLeast(0)
        set(value) = prefs.edit().putInt(KEY_LAST_SEEN_VERSION_CODE, value.coerceAtLeast(0)).apply()

    fun hasExistingInstallState(): Boolean =
        prefs.getBoolean(KEY_DEFAULT_ACTIVITIES_SEEDED, false) ||
            prefs.getBoolean(KEY_DEFAULT_MOODS_SEEDED, false) ||
            prefs.getLong(KEY_LAST_BACKUP_TS, 0L) > 0L

    var reminderEnabled: Boolean
        get() = prefs.getBoolean(KEY_REMINDER_ENABLED, false)
        set(value) = prefs.edit().putBoolean(KEY_REMINDER_ENABLED, value).apply()

    var reminderHour: Int
        get() = prefs.getInt(KEY_REMINDER_HOUR, 21).coerceIn(0, 23)
        set(value) = prefs.edit().putInt(KEY_REMINDER_HOUR, value.coerceIn(0, 23)).apply()

    var reminderMinute: Int
        get() = prefs.getInt(KEY_REMINDER_MINUTE, 0).coerceIn(0, 59)
        set(value) = prefs.edit().putInt(KEY_REMINDER_MINUTE, value.coerceIn(0, 59)).apply()

    var smartReminderEnabled: Boolean
        get() = prefs.getBoolean(KEY_SMART_REMINDER_ENABLED, false)
        set(value) = prefs.edit().putBoolean(KEY_SMART_REMINDER_ENABLED, value).apply()

    var smartReminderHour: Int
        get() = prefs.getInt(KEY_SMART_REMINDER_HOUR, 21).coerceIn(0, 23)
        set(value) = prefs.edit().putInt(KEY_SMART_REMINDER_HOUR, value.coerceIn(0, 23)).apply()

    var smartReminderMinute: Int
        get() = prefs.getInt(KEY_SMART_REMINDER_MINUTE, 0).coerceIn(0, 59)
        set(value) = prefs.edit().putInt(KEY_SMART_REMINDER_MINUTE, value.coerceIn(0, 59)).apply()

    /**
     * Resets only general app preferences back to their factory defaults.
     * Deliberately preserves App Lock/PIN, Biometrics, backup history, seeded flags,
     * and version tracking.
     */
    fun resetGeneralSettings() {
        prefs.edit()
            .putString(KEY_THEME_STYLE, AppThemeStyle.MATERIAL_YOU.name)
            .putString(KEY_THEME_MODE, ThemeMode.SYSTEM.name)
            .putString(KEY_WIDGET_THEME_MODE, WidgetThemeMode.MATCH_APP.name)
            .putBoolean(KEY_AUTO_BACKUP_ENABLED, true)
            .putBoolean(KEY_SCREEN_PRIVACY_ENABLED, false)
            .putBoolean(KEY_HAPTICS_ENABLED, true)
            .putBoolean(KEY_SOUND_EFFECTS_ENABLED, true)
            .putBoolean(KEY_REMINDER_ENABLED, false)
            .putInt(KEY_REMINDER_HOUR, 21)
            .putInt(KEY_REMINDER_MINUTE, 0)
            .putBoolean(KEY_SMART_REMINDER_ENABLED, false)
            .putInt(KEY_SMART_REMINDER_HOUR, 21)
            .putInt(KEY_SMART_REMINDER_MINUTE, 0)
            .apply()
    }

    var pinEnabled: Boolean
        get() = prefs.getBoolean(KEY_PIN_ENABLED, false)
        set(value) = prefs.edit().putBoolean(KEY_PIN_ENABLED, value).apply()

    fun setPin(pin: String) {
        require(pin.length == 4 && pin.all(Char::isDigit)) { "PIN must be exactly 4 digits" }
        val salt = ByteArray(SALT_BYTES).also { secureRandom.nextBytes(it) }
        val hashHex = pbkdf2Hex(pin, salt, PBKDF2_ITERATIONS)
        val encoded = "$PIN_HASH_V2_PREFIX${salt.toHex()}:$PBKDF2_ITERATIONS:$hashHex"
        prefs.edit()
            .putString(KEY_PIN_HASH, encoded)
            .putBoolean(KEY_PIN_ENABLED, true)
            .apply()
    }

    fun clearPin() {
        prefs.edit()
            .remove(KEY_PIN_HASH)
            .putBoolean(KEY_PIN_ENABLED, false)
            .apply()
    }

    fun hasPin(): Boolean = !prefs.getString(KEY_PIN_HASH, null).isNullOrBlank()

    fun verifyPin(pin: String): Boolean {
        if (pin.isEmpty()) return false
        val stored = prefs.getString(KEY_PIN_HASH, null)?.takeIf { it.isNotBlank() } ?: return false
        val candidate = if (stored.startsWith(PIN_HASH_V2_PREFIX)) {
            val parts = stored.split(":")
            if (parts.size != 4) return false
            val salt = hexToBytes(parts[1]) ?: return false
            val iterations = parts[2].toIntOrNull()?.takeIf { it in 1_000..100_000 } ?: return false
            val expectedHex = parts[3].lowercase(Locale.ROOT)
            val actualHex = runCatching { pbkdf2Hex(pin, salt, iterations) }.getOrNull() ?: return false
            return MessageDigest.isEqual(
                expectedHex.toByteArray(Charsets.UTF_8),
                actualHex.toByteArray(Charsets.UTF_8)
            )
        } else {
            legacySha256(pin)
        }
        return MessageDigest.isEqual(
            stored.lowercase(Locale.ROOT).toByteArray(Charsets.UTF_8),
            candidate.toByteArray(Charsets.UTF_8)
        )
    }

    private fun pbkdf2Hex(pin: String, salt: ByteArray, iterations: Int): String {
        val spec = PBEKeySpec(pin.toCharArray(), salt, iterations, PBKDF2_KEY_LENGTH_BITS)
        return try {
            val bytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
            bytes.toHex()
        } finally {
            spec.clearPassword()
        }
    }

    private fun legacySha256(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("cosmic_diary::$input".toByteArray(Charsets.UTF_8))
        return digest.toHex()
    }

    private fun ByteArray.toHex(): String =
        joinToString("") { String.format(Locale.ROOT, "%02x", it) }

    private fun hexToBytes(hex: String): ByteArray? {
        if (hex.isEmpty() || hex.length % 2 != 0) return null
        val out = ByteArray(hex.length / 2)
        for (i in out.indices) {
            val hi = hex[i * 2].digitToIntOrNull(16) ?: return null
            val lo = hex[i * 2 + 1].digitToIntOrNull(16) ?: return null
            out[i] = ((hi shl 4) or lo).toByte()
        }
        return out
    }

    companion object {
        private const val PREFS_NAME = "cosmic_diary_prefs"
        private const val KEY_THEME_STYLE = "theme_style"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_WIDGET_THEME_MODE = "widget_theme_mode"
        private const val KEY_AUTO_BACKUP_ENABLED = "auto_backup_enabled"
        private const val KEY_LAST_BACKUP_TS = "last_backup_timestamp"
        private const val KEY_LAST_BACKUP_COUNT = "last_backup_entry_count"
        private const val KEY_DEFAULT_ACTIVITIES_SEEDED = "default_activities_seeded"
        private const val KEY_DEFAULT_MOODS_SEEDED = "default_moods_seeded"
        private const val KEY_LEGACY_REMINDER_MIGRATED = "legacy_reminder_migrated"
        private const val KEY_BIOMETRIC_ENABLED = "biometric_enabled"
        private const val KEY_SCREEN_PRIVACY_ENABLED = "screen_privacy_enabled"
        private const val KEY_HAPTICS_ENABLED = "haptics_enabled"
        private const val KEY_SOUND_EFFECTS_ENABLED = "sound_effects_enabled"
        private const val KEY_LAST_SEEN_VERSION_CODE = "last_seen_version_code"
        private const val KEY_REMINDER_ENABLED = "reminder_enabled"
        private const val KEY_REMINDER_HOUR = "reminder_hour"
        private const val KEY_REMINDER_MINUTE = "reminder_minute"
        private const val KEY_SMART_REMINDER_ENABLED = "smart_reminder_enabled"
        private const val KEY_SMART_REMINDER_HOUR = "smart_reminder_hour"
        private const val KEY_SMART_REMINDER_MINUTE = "smart_reminder_minute"
        private const val KEY_PIN_ENABLED = "pin_enabled"
        private const val KEY_PIN_HASH = "pin_hash"
        private const val PIN_HASH_V2_PREFIX = "v2:"
        private const val PBKDF2_ITERATIONS = 10_000
        private const val PBKDF2_KEY_LENGTH_BITS = 256
        private const val SALT_BYTES = 16
        private val secureRandom = SecureRandom()

        /**
         * Returns true when the user upgraded from an earlier app version (either a tracked
         * `lastSeenVersionCode < currentVersionCode` or an existing pre-tracking install).
         */
        fun shouldShowWhatsNewOnLaunch(
            currentVersionCode: Int,
            lastSeenVersionCode: Int,
            hasExistingInstallState: Boolean
        ): Boolean = when {
            lastSeenVersionCode in 1 until currentVersionCode -> true
            lastSeenVersionCode == 0 && hasExistingInstallState -> true
            else -> false
        }
    }
}
