package com.cosmic.dailydiary.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.security.MessageDigest

class PreferencesManagerTest {

    private lateinit var store: FakeSharedPreferences
    private lateinit var prefs: PreferencesManager

    @Before
    fun setUp() {
        store = FakeSharedPreferences()
        prefs = PreferencesManager(mockAppContext(prefs = store))
    }

    @Test
    fun defaults_matchExpectedInitialSettings() {
        assertEquals(AppThemeStyle.MATERIAL_YOU, prefs.themeStyle)
        assertEquals(ThemeMode.SYSTEM, prefs.themeMode)
        assertTrue(prefs.autoBackupEnabled)
        assertEquals(0L, prefs.lastBackupTimestamp)
        assertEquals(0, prefs.lastBackupEntryCount)
        assertFalse(prefs.defaultActivitiesSeeded)
        assertFalse(prefs.reminderEnabled)
        assertEquals(21, prefs.reminderHour)
        assertEquals(0, prefs.reminderMinute)
        assertFalse(prefs.pinEnabled)
        assertFalse(prefs.hasPin())
    }

    @Test
    fun themeStyleAndMode_cycleAndFallbackOnInvalidValues() {
        assertEquals(AppThemeStyle.WARM_CREAM, AppThemeStyle.MATERIAL_YOU.next())
        assertEquals(AppThemeStyle.AMOLED_DARK, AppThemeStyle.WARM_CREAM.next())
        assertEquals(AppThemeStyle.MATERIAL_YOU, AppThemeStyle.AMOLED_DARK.next())

        assertEquals(AppThemeStyle.WARM_CREAM, AppThemeStyle.fromName("  warm_cream  "))
        assertEquals(AppThemeStyle.MATERIAL_YOU, AppThemeStyle.fromName("invalid"))
        assertEquals(AppThemeStyle.MATERIAL_YOU, AppThemeStyle.fromName(null))

        assertEquals(ThemeMode.DARK, ThemeMode.fromName("  dark "))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromName("bogus"))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromName(null))

        prefs.themeStyle = AppThemeStyle.AMOLED_DARK
        prefs.themeMode = ThemeMode.LIGHT
        assertEquals(AppThemeStyle.AMOLED_DARK, prefs.themeStyle)
        assertEquals(ThemeMode.LIGHT, prefs.themeMode)
    }

    @Test
    fun reminderTime_clampsOutOfRangeValues() {
        prefs.reminderHour = -3
        prefs.reminderMinute = -10
        assertEquals(0, prefs.reminderHour)
        assertEquals(0, prefs.reminderMinute)

        prefs.reminderHour = 29
        prefs.reminderMinute = 95
        assertEquals(23, prefs.reminderHour)
        assertEquals(59, prefs.reminderMinute)

        prefs.reminderHour = 8
        prefs.reminderMinute = 45
        prefs.reminderEnabled = true
        assertTrue(prefs.reminderEnabled)
        assertEquals(8, prefs.reminderHour)
        assertEquals(45, prefs.reminderMinute)
    }

    @Test
    fun getters_clampCorruptStoredValues() {
        store.edit()
            .putInt("reminder_hour", 99)
            .putInt("reminder_minute", -5)
            .putLong("last_backup_timestamp", -100L)
            .putInt("last_backup_entry_count", -4)
            .commit()

        assertEquals(23, prefs.reminderHour)
        assertEquals(0, prefs.reminderMinute)
        assertEquals(0L, prefs.lastBackupTimestamp)
        assertEquals(0, prefs.lastBackupEntryCount)
    }

    @Test
    fun pin_setVerifyAndClearLifecycleUsesV2SaltedFormat() {
        assertFalse(prefs.verifyPin("1234"))
        assertFalse(prefs.verifyPin(""))

        prefs.setPin("2468")
        assertTrue(prefs.pinEnabled)
        assertTrue(prefs.hasPin())
        assertTrue(prefs.verifyPin("2468"))
        assertFalse(prefs.verifyPin("0000"))
        assertFalse(prefs.verifyPin(""))

        val storedHash = store.getString("pin_hash", null)
        assertTrue(storedHash != null && storedHash.startsWith("v2:"))

        prefs.clearPin()
        assertFalse(prefs.pinEnabled)
        assertFalse(prefs.hasPin())
        assertFalse(prefs.verifyPin("2468"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun pin_rejectsNonFourDigitValue() {
        prefs.setPin("12a4")
    }

    @Test(expected = IllegalArgumentException::class)
    fun pin_rejectsShortValue() {
        prefs.setPin("123")
    }

    @Test
    fun pin_verifiesLegacyV1UnsaltedSha256Hash() {
        val legacyHash = MessageDigest.getInstance("SHA-256")
            .digest("cosmic_diary::4321".toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        store.edit()
            .putString("pin_hash", legacyHash)
            .putBoolean("pin_enabled", true)
            .commit()

        assertTrue(prefs.hasPin())
        assertTrue(prefs.verifyPin("4321"))
        assertFalse(prefs.verifyPin("1234"))
    }
}
