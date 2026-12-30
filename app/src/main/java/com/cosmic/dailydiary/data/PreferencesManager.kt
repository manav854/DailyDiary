package com.cosmic.dailydiary.data

import android.content.Context
import android.content.SharedPreferences
import java.security.MessageDigest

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
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: MATERIAL_YOU
    }
}

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    DARK("Dark"),
    LIGHT("Light");

    companion object {
        fun fromName(name: String?): ThemeMode =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: SYSTEM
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

    var autoBackupEnabled: Boolean
        get() = prefs.getBoolean(KEY_AUTO_BACKUP_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_AUTO_BACKUP_ENABLED, value).apply()

    var lastBackupTimestamp: Long
        get() = prefs.getLong(KEY_LAST_BACKUP_TS, 0L)
        set(value) = prefs.edit().putLong(KEY_LAST_BACKUP_TS, value).apply()

    var lastBackupEntryCount: Int
        get() = prefs.getInt(KEY_LAST_BACKUP_COUNT, 0)
        set(value) = prefs.edit().putInt(KEY_LAST_BACKUP_COUNT, value).apply()

    var reminderEnabled: Boolean
        get() = prefs.getBoolean(KEY_REMINDER_ENABLED, false)
        set(value) = prefs.edit().putBoolean(KEY_REMINDER_ENABLED, value).apply()

    var reminderHour: Int
        get() = prefs.getInt(KEY_REMINDER_HOUR, 21)
        set(value) = prefs.edit().putInt(KEY_REMINDER_HOUR, value.coerceIn(0, 23)).apply()

    var reminderMinute: Int
        get() = prefs.getInt(KEY_REMINDER_MINUTE, 0)
        set(value) = prefs.edit().putInt(KEY_REMINDER_MINUTE, value.coerceIn(0, 59)).apply()

    var pinEnabled: Boolean
        get() = prefs.getBoolean(KEY_PIN_ENABLED, false)
        set(value) = prefs.edit().putBoolean(KEY_PIN_ENABLED, value).apply()

    fun setPin(pin: String) {
        prefs.edit()
            .putString(KEY_PIN_HASH, sha256(pin))
            .putBoolean(KEY_PIN_ENABLED, true)
            .apply()
    }

    fun clearPin() {
        prefs.edit()
            .remove(KEY_PIN_HASH)
            .putBoolean(KEY_PIN_ENABLED, false)
            .apply()
    }

    fun hasPin(): Boolean = !prefs.getString(KEY_PIN_HASH, null).isNullOrEmpty()

    fun verifyPin(pin: String): Boolean {
        val stored = prefs.getString(KEY_PIN_HASH, null) ?: return false
        return stored == sha256(pin)
    }

    private fun sha256(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("cosmic_diary::$input".toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    companion object {
        private const val PREFS_NAME = "cosmic_diary_prefs"
        private const val KEY_THEME_STYLE = "theme_style"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_AUTO_BACKUP_ENABLED = "auto_backup_enabled"
        private const val KEY_LAST_BACKUP_TS = "last_backup_timestamp"
        private const val KEY_LAST_BACKUP_COUNT = "last_backup_entry_count"
        private const val KEY_REMINDER_ENABLED = "reminder_enabled"
        private const val KEY_REMINDER_HOUR = "reminder_hour"
        private const val KEY_REMINDER_MINUTE = "reminder_minute"
        private const val KEY_PIN_ENABLED = "pin_enabled"
        private const val KEY_PIN_HASH = "pin_hash"
    }
}
