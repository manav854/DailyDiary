package com.cosmic.dailydiary.notifications

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class SmartReminderLogicTest {

    @Test
    fun shouldSendNotification_skipsWhenEntryExistsTodayOrPermissionDenied() {
        assertTrue(SmartReminderLogic.shouldSendNotification(hasEntryToday = false, notificationsAllowed = true))
        assertFalse(SmartReminderLogic.shouldSendNotification(hasEntryToday = true, notificationsAllowed = true))
        assertFalse(SmartReminderLogic.shouldSendNotification(hasEntryToday = false, notificationsAllowed = false))
        assertFalse(SmartReminderLogic.shouldSendNotification(hasEntryToday = true, notificationsAllowed = false))
    }

    @Test
    fun computeInitialDelayMillis_schedulesTodayWhenFutureAndTomorrowWhenPassedOrEqual() {
        val zone = ZoneId.of("UTC")
        val morning = ZonedDateTime.of(2027, 1, 1, 9, 0, 0, 0, zone)

        // 21:00 is 12 hours after 09:00
        assertEquals(12 * 3_600_000L, SmartReminderLogic.computeInitialDelayMillis(21, 0, morning))

        // Exact match 09:00 pushes to tomorrow (+24h)
        assertEquals(24 * 3_600_000L, SmartReminderLogic.computeInitialDelayMillis(9, 0, morning))

        // Earlier time 08:30 pushes to tomorrow (+23.5h)
        assertEquals((23 * 60 + 30) * 60_000L, SmartReminderLogic.computeInitialDelayMillis(8, 30, morning))
    }

    @Test
    fun computeNextDayDelayMillis_alwaysTargetsTomorrowEvenWhenWokenEarly() {
        val zone = ZoneId.of("UTC")
        // Woken 1 minute early at 20:59 for a 21:00 reminder
        val slightlyEarly = ZonedDateTime.of(2027, 1, 1, 20, 59, 0, 0, zone)
        // Must schedule for Jan 2 at 21:00 (24h 1m), never Jan 1 at 21:00 (1m)
        assertEquals((24 * 60 + 1) * 60_000L, SmartReminderLogic.computeNextDayDelayMillis(21, 0, slightlyEarly))
    }

    @Test
    fun computeInitialDelayMillis_clampsOutOfRangeHourAndMinute() {
        val zone = ZoneId.of("UTC")
        val noon = ZonedDateTime.of(2027, 1, 1, 12, 0, 0, 0, zone)
        // hour=30 -> 23, minute=90 -> 59 (11h 59m from noon)
        assertEquals((11 * 60 + 59) * 60_000L, SmartReminderLogic.computeInitialDelayMillis(30, 90, noon))
    }
}
