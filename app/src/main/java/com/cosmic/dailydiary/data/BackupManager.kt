package com.cosmic.dailydiary.data

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.LocalDate

data class BackupPayload(
    val entries: List<DiaryEntry>,
    val activities: List<ActivityEntity>,
    val exportedAt: Long = System.currentTimeMillis()
)

object BackupManager {
    private const val BACKUP_VERSION = 2
    private const val AUTO_BACKUP_DIR = "backups"
    private const val SHARED_BACKUP_DIR = "shared_backups"
    private const val AUTO_BACKUP_FILENAME = "dailydiary_auto_backup.json"

    fun createShareableBackupUri(context: Context, json: String): Uri {
        val appContext = context.applicationContext
        val dir = File(appContext.cacheDir, SHARED_BACKUP_DIR)
        if (!dir.exists()) {
            dir.mkdirs()
        }
        val file = File(dir, "DailyDiary_backup_${LocalDate.now()}.json")
        file.writeText(json, Charsets.UTF_8)
        return FileProvider.getUriForFile(
            appContext,
            "${appContext.packageName}.fileprovider",
            file
        )
    }

    fun getLocalAutoBackupFile(context: Context): File {
        val dir = File(context.applicationContext.filesDir, AUTO_BACKUP_DIR)
        if (!dir.exists()) {
            dir.mkdirs()
        }
        return File(dir, AUTO_BACKUP_FILENAME)
    }

    fun hasLocalAutoBackup(context: Context): Boolean {
        val file = File(File(context.applicationContext.filesDir, AUTO_BACKUP_DIR), AUTO_BACKUP_FILENAME)
        return file.exists() && file.length() > 0L
    }

    fun saveLocalAutoBackup(
        context: Context,
        entries: List<DiaryEntry>,
        activities: List<ActivityEntity>,
        timestamp: Long = System.currentTimeMillis()
    ): File {
        val target = getLocalAutoBackupFile(context)
        val tmp = File(target.parentFile, "$AUTO_BACKUP_FILENAME.tmp")
        val json = exportToJson(entries, activities, timestamp)
        tmp.writeText(json, Charsets.UTF_8)
        if (target.exists()) {
            target.delete()
        }
        if (!tmp.renameTo(target)) {
            target.writeText(json, Charsets.UTF_8)
            tmp.delete()
        }
        // Best-effort secondary copy in app-specific external files for easy manual access
        runCatching {
            val extDir = context.applicationContext.getExternalFilesDir(AUTO_BACKUP_DIR)
            if (extDir != null) {
                if (!extDir.exists()) extDir.mkdirs()
                File(extDir, AUTO_BACKUP_FILENAME).writeText(json, Charsets.UTF_8)
            }
        }
        // Notify Android Auto Backup (Google Account) that app data changed
        runCatching {
            android.app.backup.BackupManager(context.applicationContext).dataChanged()
        }
        return target
    }

    fun readLocalAutoBackup(context: Context): String? {
        val primary = File(File(context.applicationContext.filesDir, AUTO_BACKUP_DIR), AUTO_BACKUP_FILENAME)
        if (primary.exists() && primary.length() > 0L) {
            return primary.readText(Charsets.UTF_8)
        }
        val extFile = context.applicationContext.getExternalFilesDir(AUTO_BACKUP_DIR)
            ?.let { File(it, AUTO_BACKUP_FILENAME) }
        if (extFile != null && extFile.exists() && extFile.length() > 0L) {
            return extFile.readText(Charsets.UTF_8)
        }
        return null
    }

    fun exportToJson(
        entries: List<DiaryEntry>,
        activities: List<ActivityEntity>,
        exportedAt: Long = System.currentTimeMillis()
    ): String {
        val root = JSONObject()
        root.put("app", "DailyDiary")
        root.put("version", BACKUP_VERSION)
        root.put("exportedAt", exportedAt)

        val activitiesArray = JSONArray()
        activities.forEach { activity ->
            val obj = JSONObject()
            obj.put("key", activity.key)
            obj.put("label", activity.label)
            obj.put("emoji", activity.emoji)
            obj.put("category", activity.category)
            obj.put("isDefault", activity.isDefault)
            obj.put("sortOrder", activity.sortOrder)
            activitiesArray.put(obj)
        }
        root.put("activities", activitiesArray)

        val entriesArray = JSONArray()
        entries.forEach { entry ->
            val obj = JSONObject()
            obj.put("id", entry.id)
            obj.put("date", entry.date)
            obj.put("moodLevel", entry.moodLevel)
            obj.put("activitiesCsv", entry.activitiesCsv)
            obj.put("prompt", entry.prompt)
            obj.put("note", entry.note)
            obj.put("createdAt", entry.createdAt)
            entriesArray.put(obj)
        }
        root.put("entries", entriesArray)

        return root.toString(2)
    }

    fun importFromJson(json: String): BackupPayload {
        val root = JSONObject(json)
        val exportedAt = root.optLong("exportedAt", System.currentTimeMillis())

        val activities = mutableListOf<ActivityEntity>()
        val activitiesArray = root.optJSONArray("activities")
        if (activitiesArray != null) {
            for (i in 0 until activitiesArray.length()) {
                val obj = activitiesArray.optJSONObject(i) ?: continue
                val key = obj.optString("key").trim()
                val label = obj.optString("label").trim()
                if (key.isEmpty() || label.isEmpty()) continue
                activities.add(
                    ActivityEntity(
                        key = key,
                        label = label,
                        emoji = obj.optString("emoji", "⭐"),
                        category = obj.optString("category", ActivityCategory.HOBBIES.name),
                        isDefault = obj.optBoolean("isDefault", false),
                        sortOrder = obj.optInt("sortOrder", 100)
                    )
                )
            }
        }

        val entries = mutableListOf<DiaryEntry>()
        val entriesArray = root.optJSONArray("entries")
        if (entriesArray != null) {
            for (i in 0 until entriesArray.length()) {
                val obj = entriesArray.optJSONObject(i) ?: continue
                val date = obj.optString("date").trim()
                if (date.isEmpty()) continue
                entries.add(
                    DiaryEntry(
                        id = 0L, // Let Room auto-generate IDs to avoid overwriting unrelated rows
                        date = date,
                        moodLevel = obj.optInt("moodLevel", 3).coerceIn(1, 5),
                        activitiesCsv = obj.optString("activitiesCsv", ""),
                        prompt = obj.optString("prompt", ""),
                        note = obj.optString("note", ""),
                        createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                    )
                )
            }
        }

        return BackupPayload(entries = entries, activities = activities, exportedAt = exportedAt)
    }
}
