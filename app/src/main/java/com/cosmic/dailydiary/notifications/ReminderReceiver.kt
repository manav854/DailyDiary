package com.cosmic.dailydiary.notifications

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.cosmic.dailydiary.MainActivity
import com.cosmic.dailydiary.R
import com.cosmic.dailydiary.data.DiaryDatabase
import com.cosmic.dailydiary.data.PreferencesManager
import com.cosmic.dailydiary.data.ReminderEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.Calendar

object ReminderScheduler {
    const val CHANNEL_ID = "cosmic_diary_daily_reminder"
    private const val LEGACY_REQUEST_CODE = 1001
    private const val BASE_REQUEST_CODE = 3000
    const val BASE_NOTIFICATION_ID = 4000
    const val EXTRA_REMINDER_ID = "extra_reminder_id"
    const val EXTRA_REMINDER_LABEL = "extra_reminder_label"

    fun ensureChannel(context: Context) {
        val appContext = context.applicationContext
        val manager = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Daily Diary Reminders",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Gentle daily nudges to log your mood and cosmic reflections"
        }
        manager.createNotificationChannel(channel)
    }

    fun scheduleReminder(context: Context, reminder: ReminderEntity) {
        val appContext = context.applicationContext
        val safeHour = reminder.hour.coerceIn(0, 23)
        val safeMinute = reminder.minute.coerceIn(0, 59)
        ensureChannel(appContext)
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
            ?: return
        val requestCode = BASE_REQUEST_CODE + (reminder.id.toInt() and 0xFFFF)
        val intent = Intent(appContext, ReminderReceiver::class.java).apply {
            putExtra(EXTRA_REMINDER_ID, reminder.id)
            putExtra(EXTRA_REMINDER_LABEL, reminder.label)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            appContext,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val calendar = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, safeHour)
            set(Calendar.MINUTE, safeMinute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }

        alarmManager.setInexactRepeating(
            AlarmManager.RTC_WAKEUP,
            calendar.timeInMillis,
            AlarmManager.INTERVAL_DAY,
            pendingIntent
        )
    }

    fun cancelReminder(context: Context, reminderId: Long) {
        val appContext = context.applicationContext
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
            ?: return
        val requestCode = BASE_REQUEST_CODE + (reminderId.toInt() and 0xFFFF)
        val intent = Intent(appContext, ReminderReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            appContext,
            requestCode,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        ) ?: return
        alarmManager.cancel(pendingIntent)
        pendingIntent.cancel()
    }

    fun cancelLegacy(context: Context) {
        val appContext = context.applicationContext
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
            ?: return
        val intent = Intent(appContext, ReminderReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            appContext,
            LEGACY_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        ) ?: return
        alarmManager.cancel(pendingIntent)
        pendingIntent.cancel()
    }

    fun scheduleDaily(context: Context, hour: Int, minute: Int) {
        scheduleReminder(
            context,
            ReminderEntity(
                id = 0L,
                label = "Daily Check-in",
                hour = hour,
                minute = minute,
                isEnabled = true
            )
        )
    }

    fun cancel(context: Context) {
        cancelLegacy(context)
        cancelReminder(context, 0L)
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val appContext = context.applicationContext
        ReminderScheduler.ensureChannel(appContext)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        val notificationManager = NotificationManagerCompat.from(appContext)
        if (!notificationManager.areNotificationsEnabled()) {
            return
        }

        val reminderId = intent?.getLongExtra(ReminderScheduler.EXTRA_REMINDER_ID, 0L) ?: 0L
        val label = intent?.getStringExtra(ReminderScheduler.EXTRA_REMINDER_LABEL)
            ?.takeIf { it.isNotBlank() }
            ?: "How was your orbit today?"
        val notificationId = ReminderScheduler.BASE_NOTIFICATION_ID + (reminderId.toInt() and 0xFFFF)

        val openIntent = Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            appContext,
            reminderId.toInt() and 0xFFFF,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(appContext, ReminderScheduler.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_planet)
            .setContentTitle("$label ✨")
            .setContentText("Take 60 seconds to capture your mood and a tiny reflection.")
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(contentPendingIntent)
            .build()

        runCatching {
            notificationManager.notify(notificationId, notification)
        }
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        val shouldReschedule = action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED ||
            action == Intent.ACTION_TIME_CHANGED ||
            action == Intent.ACTION_TIMEZONE_CHANGED
        if (!shouldReschedule) return

        val appContext = context.applicationContext
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                runCatching {
                    val prefs = PreferencesManager(appContext)
                    if (prefs.smartReminderEnabled) {
                        SmartReminderScheduler.scheduleDaily(
                            appContext,
                            prefs.smartReminderHour,
                            prefs.smartReminderMinute
                        )
                    }
                    val dao = DiaryDatabase.getInstance(appContext).diaryDao()
                    val reminders = dao.getAllRemindersOnce()
                    reminders.filter { it.isEnabled }.forEach { reminder ->
                        ReminderScheduler.scheduleReminder(appContext, reminder)
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
