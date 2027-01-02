# Add project specific ProGuard rules here.

# Keep DailyDiary backup DTOs, Room entities, and data models for safe JSON serialization & R8 minification
-keep @androidx.annotation.Keep class * { *; }
-keep class com.cosmic.dailydiary.data.BackupPayload { *; }
-keep class com.cosmic.dailydiary.data.BackupRestoreBundle { *; }
-keep class com.cosmic.dailydiary.data.RecordedAudioMemo { *; }
-keep class com.cosmic.dailydiary.data.DiaryEntry { *; }
-keep class com.cosmic.dailydiary.data.ActivityEntity { *; }
-keep class com.cosmic.dailydiary.data.MoodEntity { *; }
-keep class com.cosmic.dailydiary.data.GoalEntity { *; }
-keep class com.cosmic.dailydiary.data.ReminderEntity { *; }
-keep class com.cosmic.dailydiary.data.BackupManager { *; }
-keep class com.cosmic.dailydiary.data.BackupCrypto { *; }
-keep class com.cosmic.dailydiary.data.BackupFileFormat { *; }
-keep class com.cosmic.dailydiary.data.WrongBackupPasswordException { *; }
-keep class com.cosmic.dailydiary.data.TrashUtils { *; }
-keep class com.cosmic.dailydiary.data.TrashCleanupHelper { *; }
-keep class com.cosmic.dailydiary.data.MediaFileUtils { *; }
-keep class com.cosmic.dailydiary.data.PhotoStorageManager { *; }
-keep class com.cosmic.dailydiary.data.AudioMemoManager { *; }
-keep class com.cosmic.dailydiary.data.ExternalDiaryImporter { *; }
-keep class com.cosmic.dailydiary.data.ExternalImportSource { *; }
-keep class com.cosmic.dailydiary.data.ImportedDiaryRecord { *; }
-keep class com.cosmic.dailydiary.data.ExternalImportPreview { *; }
-keep class com.cosmic.dailydiary.data.ExternalImportProgress { *; }
-keep class com.cosmic.dailydiary.data.ExternalImportSummary { *; }
-keep class com.cosmic.dailydiary.data.StagedExternalImport { *; }
-keep class com.cosmic.dailydiary.data.UpdateInfo { *; }
-keep class com.cosmic.dailydiary.data.UpdateChecker { *; }
-keep class com.cosmic.dailydiary.data.ChangelogFormatter { *; }
-keep class com.cosmic.dailydiary.data.ChangelogBlock { *; }
-keep class com.cosmic.dailydiary.data.ChangelogBlock$* { *; }
-keep class com.cosmic.dailydiary.data.ChangelogSpan { *; }
-keep enum com.cosmic.dailydiary.data.** { *; }

# Keep centralized haptic & procedural sound feedback engine
-keep class com.cosmic.dailydiary.ui.feedback.** { *; }

# Keep Room database & DAO implementations
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }

# Keep annotation metadata (SerializedName/SerialName/Keep) if serialization libraries are added
-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod

# Keep org.json classes used by BackupManager
-keep class org.json.** { *; }

# Keep WorkManager worker instantiated via reflection
-keep class com.cosmic.dailydiary.notifications.SmartReminderWorker { *; }

# Keep broadcast receivers registered in AndroidManifest.xml
-keep class com.cosmic.dailydiary.notifications.ReminderReceiver { *; }
-keep class com.cosmic.dailydiary.notifications.BootReceiver { *; }

# Keep Jetpack Glance widget components, receivers, actions, and ActionParameters keys
-keep class com.cosmic.dailydiary.widget.** { *; }
-keep class androidx.glance.action.ActionParameters** { *; }
-keep class androidx.glance.appwidget.action.ActionCallbackBroadcastReceiver { *; }
-keep class * implements androidx.glance.appwidget.action.ActionCallback {
    public <init>();
    *;
}
-keep class * extends androidx.glance.appwidget.GlanceAppWidget {
    public <init>();
    *;
}
-keep class * extends androidx.glance.appwidget.GlanceAppWidgetReceiver {
    public <init>();
    *;
}
