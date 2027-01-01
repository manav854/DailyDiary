package com.cosmic.dailydiary.notifications

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.cosmic.dailydiary.MainActivity
import com.cosmic.dailydiary.R
import com.cosmic.dailydiary.data.DiaryDatabase
import com.cosmic.dailydiary.data.PreferencesManager
import java.time.Duration
import java.time.LocalDate
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

/**
 * Pure-JVM decision and delay helpers for the WorkManager-backed Smart Daily Reminder.
 */
object SmartReminderLogic {

    /**
     * Returns true only when notifications are permitted and no entry has been logged today.
     * If today already has at least one entry, the notification is skipped silently.
     */
    fun shouldSendNotification(hasEntryToday: Boolean, notificationsAllowed: Boolean): Boolean =
        notificationsAllowed && !hasEntryToday

    /**
     * Computes delay in milliseconds until the next occurrence of [hour]:[minute]:00.
     * If that time has already passed today (or equals [now]), targets tomorrow.
     */
    fun computeInitialDelayMillis(
        hour: Int,
        minute: Int,
        now: ZonedDateTime = ZonedDateTime.now()
    ): Long {
        val safeHour = hour.coerceIn(0, 23)
        val safeMinute = minute.coerceIn(0, 59)
        var target = now.withHour(safeHour).withMinute(safeMinute).withSecond(0).withNano(0)
        if (!target.isAfter(now)) {
            target = target.plusDays(1)
        }
        return Duration.between(now, target).toMillis().coerceAtLeast(1_000L)
    }

    /**
     * Computes delay targeting tomorrow's [hour]:[minute]:00 so a slightly early worker wake-up
     * can never reschedule and fire a second time on the same calendar day.
     */
    fun computeNextDayDelayMillis(
        hour: Int,
        minute: Int,
        now: ZonedDateTime = ZonedDateTime.now()
    ): Long {
        val safeHour = hour.coerceIn(0, 23)
        val safeMinute = minute.coerceIn(0, 59)
        val tomorrowTarget = now.toLocalDate()
            .plusDays(1)
            .atTime(safeHour, safeMinute)
            .atZone(now.zone)
        return Duration.between(now, tomorrowTarget).toMillis().coerceAtLeast(60_000L)
    }
}

object SmartReminderScheduler {
    const val UNIQUE_WORK_NAME = "smart_daily_reminder_work"
    const val NOTIFICATION_ID = 4999

    fun scheduleDaily(context: Context, hour: Int, minute: Int) {
        val appContext = context.applicationContext
        val safeHour = hour.coerceIn(0, 23)
        val safeMinute = minute.coerceIn(0, 59)
        ReminderScheduler.ensureChannel(appContext)
        ReminderScheduler.cancelLegacy(appContext)

        val delayMillis = SmartReminderLogic.computeInitialDelayMillis(safeHour, safeMinute)
        enqueueUnique(appContext, delayMillis)
    }

    internal fun scheduleNextDay(context: Context, hour: Int, minute: Int) {
        val appContext = context.applicationContext
        val delayMillis = SmartReminderLogic.computeNextDayDelayMillis(hour, minute)
        enqueueUnique(appContext, delayMillis)
    }

    fun cancel(context: Context) {
        val appContext = context.applicationContext
        runCatching {
            WorkManager.getInstance(appContext).cancelUniqueWork(UNIQUE_WORK_NAME)
        }
        ReminderScheduler.cancelLegacy(appContext)
    }

    private fun enqueueUnique(context: Context, delayMillis: Long) {
        val request = OneTimeWorkRequestBuilder<SmartReminderWorker>()
            .setInitialDelay(delayMillis, TimeUnit.MILLISECONDS)
            .addTag(UNIQUE_WORK_NAME)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            UNIQUE_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            request
        )
    }
}

/**
 * WorkManager worker that checks Room for any diary entry dated today before notifying.
 * If today already has an entry, the reminder is skipped silently and tomorrow's check is scheduled.
 */
class SmartReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val prefs = PreferencesManager(applicationContext)
        if (!prefs.smartReminderEnabled) {
            return Result.success()
        }

        return try {
            val dao = DiaryDatabase.getInstance(applicationContext).diaryDao()
            runCatching {
                com.cosmic.dailydiary.data.TrashCleanupHelper.purgeExpired(applicationContext, dao)
            }
            val todayKey = LocalDate.now().toString()
            val hasEntryToday = dao
                .getEntriesByDate(todayKey)
                .isNotEmpty()

            val notificationsAllowed = hasNotificationPermission(applicationContext)
            if (SmartReminderLogic.shouldSendNotification(hasEntryToday, notificationsAllowed)) {
                postReminderNotification(applicationContext)
            }

            SmartReminderScheduler.scheduleNextDay(
                applicationContext,
                prefs.smartReminderHour,
                prefs.smartReminderMinute
            )
            Result.success()
        } catch (e: Exception) {
            if (runAttemptCount < 2) {
                Result.retry()
            } else {
                // Keep future daily checks alive even after repeated transient errors
                if (prefs.smartReminderEnabled) {
                    runCatching {
                        SmartReminderScheduler.scheduleNextDay(
                            applicationContext,
                            prefs.smartReminderHour,
                            prefs.smartReminderMinute
                        )
                    }
                }
                Result.success()
            }
        }
    }

    private fun hasNotificationPermission(context: Context): Boolean {
        val runtimeGranted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        if (!runtimeGranted) return false
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    private fun postReminderNotification(context: Context) {
        ReminderScheduler.ensureChannel(context)
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            SmartReminderScheduler.NOTIFICATION_ID,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, ReminderScheduler.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_planet)
            .setContentTitle("How was your orbit today? ✨")
            .setContentText("Take 60 seconds to log your mood, #tags, and a quick reflection.")
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(contentPendingIntent)
            .build()

        runCatching {
            NotificationManagerCompat.from(context)
                .notify(SmartReminderScheduler.NOTIFICATION_ID, notification)
        }
    }
}
