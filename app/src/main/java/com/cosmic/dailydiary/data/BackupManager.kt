package com.cosmic.dailydiary.data

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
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
    private const val TEMP_SUFFIX = ".tmp"
    private const val BAK_SUFFIX = ".bak"
    private const val SHARED_FILE_RETENTION_MS = 86_400_000L
    private const val MAX_BACKUP_JSON_CHARS = 50_000_000

    private val fileLock = Any()

    fun createShareableBackupUri(context: Context, json: String): Uri {
        val appContext = context.applicationContext
        val file = synchronized(fileLock) {
            val dir = ensureDir(File(appContext.cacheDir, SHARED_BACKUP_DIR))
            val target = File(dir, "DailyDiary_backup_${LocalDate.now()}.json")
            writeAtomically(target, json)
            cleanupStaleSharedFiles(dir, keepName = target.name)
            target
        }
        return FileProvider.getUriForFile(
            appContext,
            "${appContext.packageName}.fileprovider",
            file
        )
    }

    fun getLocalAutoBackupFile(context: Context): File {
        val dir = ensureDir(File(context.applicationContext.filesDir, AUTO_BACKUP_DIR))
        return File(dir, AUTO_BACKUP_FILENAME)
    }

    fun hasLocalAutoBackup(context: Context): Boolean {
        val appContext = context.applicationContext
        val primary = File(File(appContext.filesDir, AUTO_BACKUP_DIR), AUTO_BACKUP_FILENAME)
        if (primary.isFile && primary.length() > 0L) return true
        val extFile = runCatching {
            appContext.getExternalFilesDir(AUTO_BACKUP_DIR)?.let { File(it, AUTO_BACKUP_FILENAME) }
        }.getOrNull()
        return extFile != null && extFile.isFile && extFile.length() > 0L
    }

    fun saveLocalAutoBackup(
        context: Context,
        entries: List<DiaryEntry>,
        activities: List<ActivityEntity>,
        timestamp: Long = System.currentTimeMillis()
    ): File {
        val appContext = context.applicationContext
        val json = exportToJson(entries, activities, timestamp)
        val target = synchronized(fileLock) {
            val primary = getLocalAutoBackupFile(appContext)
            writeAtomically(primary, json)
            // Best-effort atomic secondary copy in app-specific external files for easy manual access
            runCatching {
                val extDir = appContext.getExternalFilesDir(AUTO_BACKUP_DIR)
                if (extDir != null) {
                    writeAtomically(File(extDir, AUTO_BACKUP_FILENAME), json)
                }
            }
            primary
        }
        // Notify Android Auto Backup (Google Account) that app data changed
        runCatching {
            android.app.backup.BackupManager(appContext).dataChanged()
        }
        return target
    }

    fun readLocalAutoBackup(context: Context): String? {
        val appContext = context.applicationContext
        return synchronized(fileLock) {
            val primary = File(File(appContext.filesDir, AUTO_BACKUP_DIR), AUTO_BACKUP_FILENAME)
            val primaryText = if (primary.isFile && primary.length() > 0L) {
                runCatching { primary.readText(Charsets.UTF_8) }.getOrNull()?.takeIf { it.isNotBlank() }
            } else {
                null
            }
            if (primaryText != null) return@synchronized primaryText

            val extFile = runCatching {
                appContext.getExternalFilesDir(AUTO_BACKUP_DIR)?.let { File(it, AUTO_BACKUP_FILENAME) }
            }.getOrNull()
            if (extFile != null && extFile.isFile && extFile.length() > 0L) {
                runCatching { extFile.readText(Charsets.UTF_8) }.getOrNull()?.takeIf { it.isNotBlank() }
            } else {
                null
            }
        }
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
        if (json.isBlank()) {
            throw IllegalArgumentException("Backup file is empty")
        }
        if (json.length > MAX_BACKUP_JSON_CHARS) {
            throw IllegalArgumentException("Backup file is too large")
        }

        val root = JSONObject(json)
        val hasExportedAt = root.has("exportedAt") && !root.isNull("exportedAt")
        val exportedAt = root.optSafeLong("exportedAt", System.currentTimeMillis())
        val fallbackCreatedAt = if (hasExportedAt) exportedAt else 0L

        val activitiesArray = root.optValidatedArray("activities")
        val entriesArray = root.optValidatedArray("entries")
        if (activitiesArray == null && entriesArray == null) {
            throw IllegalArgumentException("Invalid backup format: missing entries or activities")
        }

        val activities = mutableListOf<ActivityEntity>()
        val seenActivityKeys = HashSet<String>()
        if (activitiesArray != null) {
            for (i in 0 until activitiesArray.length()) {
                val obj = activitiesArray.optJSONObject(i) ?: continue
                val key = obj.optSafeString("key").trim()
                val label = obj.optSafeString("label").trim()
                if (key.isEmpty() || label.isEmpty() || !seenActivityKeys.add(key)) continue
                activities.add(
                    ActivityEntity(
                        key = key,
                        label = label,
                        emoji = obj.optSafeString("emoji", "⭐").trim().ifEmpty { "⭐" },
                        category = ActivityCategory.fromName(
                            obj.optSafeString("category", ActivityCategory.HOBBIES.name)
                        ).name,
                        isDefault = obj.optSafeBoolean("isDefault", false),
                        sortOrder = obj.optSafeInt("sortOrder", 100)
                    )
                )
            }
        }

        val entries = mutableListOf<DiaryEntry>()
        if (entriesArray != null) {
            for (i in 0 until entriesArray.length()) {
                val obj = entriesArray.optJSONObject(i) ?: continue
                val rawDate = obj.optSafeString("date").trim()
                val parsedDate = runCatching { LocalDate.parse(rawDate) }.getOrNull() ?: continue
                val normalizedCsv = obj.optSafeString("activitiesCsv", "")
                    .split(",")
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .distinct()
                    .joinToString(",")
                entries.add(
                    DiaryEntry(
                        id = 0L, // Let Room auto-generate IDs to avoid overwriting unrelated rows
                        date = parsedDate.toString(),
                        moodLevel = obj.optSafeInt("moodLevel", 3).coerceIn(1, 5),
                        activitiesCsv = normalizedCsv,
                        prompt = obj.optSafeString("prompt", ""),
                        note = obj.optSafeString("note", "").trim(),
                        createdAt = obj.optSafeLong("createdAt", fallbackCreatedAt)
                    )
                )
            }
        }

        return BackupPayload(entries = entries, activities = activities, exportedAt = exportedAt)
    }

    private fun ensureDir(dir: File): File {
        if (!dir.exists() && !dir.mkdirs() && !dir.exists()) {
            throw IOException("Failed to create backup directory: ${dir.path}")
        }
        return dir
    }

    private fun writeAtomically(target: File, content: String) {
        val parent = target.parentFile
            ?: throw IOException("Backup target has no parent directory: ${target.path}")
        ensureDir(parent)
        val tmp = File(parent, "${target.name}$TEMP_SUFFIX")
        val bak = File(parent, "${target.name}$BAK_SUFFIX")
        try {
            FileOutputStream(tmp).use { fos ->
                fos.write(content.toByteArray(Charsets.UTF_8))
                fos.flush()
                fos.fd.sync()
            }
            if (!tmp.renameTo(target)) {
                val hadTarget = target.exists()
                if (hadTarget) {
                    if (bak.exists()) bak.delete()
                    if (!target.renameTo(bak)) {
                        throw IOException("Failed to rotate existing backup file")
                    }
                }
                if (!tmp.renameTo(target)) {
                    if (hadTarget && bak.exists()) {
                        bak.renameTo(target)
                    }
                    throw IOException("Failed to move temp backup into place")
                }
                if (bak.exists()) bak.delete()
            }
        } finally {
            if (tmp.exists()) {
                tmp.delete()
            }
            if (bak.exists() && target.isFile && target.length() > 0L) {
                bak.delete()
            }
        }
    }

    private fun cleanupStaleSharedFiles(dir: File, keepName: String) {
        val cutoff = System.currentTimeMillis() - SHARED_FILE_RETENTION_MS
        dir.listFiles()?.forEach { file ->
            if (!file.isFile || file.name == keepName) return@forEach
            val isTemp = file.name.endsWith(TEMP_SUFFIX) || file.name.endsWith(BAK_SUFFIX)
            if (isTemp || file.lastModified() < cutoff) {
                file.delete()
            }
        }
    }

    private fun JSONObject.optValidatedArray(name: String): JSONArray? {
        if (!has(name) || isNull(name)) return null
        return optJSONArray(name)
            ?: throw IllegalArgumentException("Invalid backup format: '$name' must be an array")
    }

    private fun JSONObject.optSafeString(name: String, fallback: String = ""): String {
        if (!has(name) || isNull(name)) return fallback
        val raw = opt(name) ?: return fallback
        return if (raw is String) raw else fallback
    }

    private fun JSONObject.optSafeInt(name: String, fallback: Int): Int {
        if (!has(name) || isNull(name)) return fallback
        return when (val raw = opt(name)) {
            is Int -> raw
            is Long -> raw.coerceIn(Int.MIN_VALUE.toLong(), Int.MAX_VALUE.toLong()).toInt()
            is Number -> {
                val d = raw.toDouble()
                if (!d.isFinite()) fallback else d.coerceIn(Int.MIN_VALUE.toDouble(), Int.MAX_VALUE.toDouble()).toInt()
            }
            is String -> raw.trim().toIntOrNull() ?: fallback
            else -> fallback
        }
    }

    private fun JSONObject.optSafeLong(name: String, fallback: Long): Long {
        if (!has(name) || isNull(name)) return fallback
        return when (val raw = opt(name)) {
            is Long -> raw
            is Int -> raw.toLong()
            is Number -> {
                val d = raw.toDouble()
                if (!d.isFinite()) fallback else d.toLong()
            }
            is String -> raw.trim().toLongOrNull() ?: fallback
            else -> fallback
        }
    }

    private fun JSONObject.optSafeBoolean(name: String, fallback: Boolean): Boolean {
        if (!has(name) || isNull(name)) return fallback
        return when (val raw = opt(name)) {
            is Boolean -> raw
            is String -> when {
                raw.trim().equals("true", ignoreCase = true) -> true
                raw.trim().equals("false", ignoreCase = true) -> false
                else -> fallback
            }
            else -> fallback
        }
    }
}
