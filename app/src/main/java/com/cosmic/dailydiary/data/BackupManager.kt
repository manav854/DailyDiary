package com.cosmic.dailydiary.data

import android.content.Context
import android.net.Uri
import androidx.annotation.Keep
import androidx.core.content.FileProvider
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@Keep
data class BackupPayload(
    val entries: List<DiaryEntry>,
    val activities: List<ActivityEntity>,
    val exportedAt: Long = System.currentTimeMillis(),
    val moods: List<MoodEntity> = emptyList(),
    val goals: List<GoalEntity> = emptyList(),
    val reminders: List<ReminderEntity> = emptyList()
)

object BackupManager {
    private const val BACKUP_VERSION = 4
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
            val target = File(dir, "DailyDiary_Backup_${LocalDate.now()}.json")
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
        timestamp: Long = System.currentTimeMillis(),
        moods: List<MoodEntity> = emptyList(),
        goals: List<GoalEntity> = emptyList(),
        reminders: List<ReminderEntity> = emptyList()
    ): File {
        val appContext = context.applicationContext
        val json = exportToJson(
            entries = entries,
            activities = activities,
            exportedAt = timestamp,
            moods = moods,
            goals = goals,
            reminders = reminders
        )
        val target = synchronized(fileLock) {
            val primary = getLocalAutoBackupFile(appContext)
            writeAtomically(primary, json)
            runCatching {
                val extDir = appContext.getExternalFilesDir(AUTO_BACKUP_DIR)
                if (extDir != null) {
                    writeAtomically(File(extDir, AUTO_BACKUP_FILENAME), json)
                }
            }
            primary
        }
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
        exportedAt: Long = System.currentTimeMillis(),
        moods: List<MoodEntity> = emptyList(),
        goals: List<GoalEntity> = emptyList(),
        reminders: List<ReminderEntity> = emptyList()
    ): String {
        val root = JSONObject()
        root.put("app", "DailyDiary")
        root.put("version", BACKUP_VERSION)
        root.put("exportedAt", exportedAt)

        val moodsArray = JSONArray()
        moods.forEach { mood ->
            val obj = JSONObject()
            obj.put("key", mood.key)
            obj.put("level", mood.level)
            obj.put("label", mood.label)
            obj.put("iconKey", mood.iconKey)
            obj.put("colorHex", mood.colorHex)
            obj.put("secondaryColorHex", mood.secondaryColorHex)
            obj.put("cosmicTag", mood.cosmicTag)
            obj.put("isDefault", mood.isDefault)
            obj.put("isArchived", mood.isArchived)
            obj.put("sortOrder", mood.sortOrder)
            moodsArray.put(obj)
        }
        root.put("moods", moodsArray)

        val activitiesArray = JSONArray()
        activities.forEach { activity ->
            val obj = JSONObject()
            obj.put("key", activity.key)
            obj.put("label", activity.label)
            obj.put("emoji", activity.emoji)
            obj.put("category", activity.category)
            obj.put("isDefault", activity.isDefault)
            obj.put("sortOrder", activity.sortOrder)
            obj.put("isArchived", activity.isArchived)
            activitiesArray.put(obj)
        }
        root.put("activities", activitiesArray)

        val goalsArray = JSONArray()
        goals.forEach { goal ->
            val obj = JSONObject()
            obj.put("id", goal.id)
            obj.put("title", goal.title)
            obj.put("activityKey", goal.activityKey)
            obj.put("period", goal.period)
            obj.put("targetCount", goal.targetCount)
            obj.put("isArchived", goal.isArchived)
            obj.put("createdAt", goal.createdAt)
            goalsArray.put(obj)
        }
        root.put("goals", goalsArray)

        val remindersArray = JSONArray()
        reminders.forEach { reminder ->
            val obj = JSONObject()
            obj.put("label", reminder.label)
            obj.put("hour", reminder.hour)
            obj.put("minute", reminder.minute)
            obj.put("isEnabled", reminder.isEnabled)
            obj.put("createdAt", reminder.createdAt)
            remindersArray.put(obj)
        }
        root.put("reminders", remindersArray)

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
            obj.put("photoPathsCsv", entry.photoPathsCsv)
            obj.put("customMoodKey", entry.customMoodKey)
            obj.put("templateId", entry.templateId)
            obj.put("tagsCsv", entry.tagsCsv)
            entriesArray.put(obj)
        }
        root.put("entries", entriesArray)

        return root.toString(2)
    }

    fun importFromJson(json: String): BackupPayload {
        val cleaned = json.removePrefix("\uFEFF").trim()
        if (cleaned.isEmpty()) {
            throw IllegalArgumentException("Backup file is empty")
        }
        if (cleaned.length > MAX_BACKUP_JSON_CHARS) {
            throw IllegalArgumentException("Backup file is too large")
        }

        // Support legacy entries-only backups exported as a top-level JSON array
        val root: JSONObject = if (cleaned.startsWith("[")) {
            JSONObject().put("entries", JSONArray(cleaned))
        } else {
            JSONObject(cleaned)
        }

        val hasExportedAt = root.has("exportedAt") && !root.isNull("exportedAt")
        val exportedAt = root.optSafeLong("exportedAt", System.currentTimeMillis())
        val fallbackCreatedAt = if (hasExportedAt) exportedAt else 0L

        val activitiesArray = root.optValidatedArray("activities")
        val entriesArray = root.optValidatedArray("entries")
        val moodsArray = root.optValidatedArray("moods")
        val goalsArray = root.optValidatedArray("goals")
        val remindersArray = root.optValidatedArray("reminders")

        if (activitiesArray == null && entriesArray == null && moodsArray == null && goalsArray == null && remindersArray == null) {
            throw IllegalArgumentException("Invalid backup format: missing entries or activities")
        }

        val moods = mutableListOf<MoodEntity>()
        val seenMoodKeys = HashSet<String>()
        if (moodsArray != null) {
            for (i in 0 until moodsArray.length()) {
                val obj = moodsArray.optJSONObject(i) ?: continue
                val key = obj.optSafeString("key").trim()
                val label = obj.optSafeString("label").trim()
                if (key.isEmpty() || label.isEmpty() || !seenMoodKeys.add(key)) continue
                moods.add(
                    MoodEntity(
                        key = key,
                        level = obj.optMoodLevel("level", "mood", 3),
                        label = label,
                        iconKey = obj.optSafeString("iconKey", "neutral").trim().ifEmpty { "neutral" },
                        colorHex = obj.optSafeColorHex("colorHex", 0xFF4EA8DEL),
                        secondaryColorHex = obj.optSafeColorHex("secondaryColorHex", 0xFF8CCCF2L),
                        cosmicTag = obj.optSafeString("cosmicTag", "").trim(),
                        isDefault = obj.optSafeBoolean("isDefault", false),
                        isArchived = obj.optSafeBoolean("isArchived", false),
                        sortOrder = obj.optSafeInt("sortOrder", 100)
                    )
                )
            }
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
                        sortOrder = obj.optSafeInt("sortOrder", 100),
                        isArchived = obj.optSafeBoolean("isArchived", false)
                    )
                )
            }
        }

        val goals = mutableListOf<GoalEntity>()
        val seenGoalIds = HashSet<String>()
        if (goalsArray != null) {
            for (i in 0 until goalsArray.length()) {
                val obj = goalsArray.optJSONObject(i) ?: continue
                val id = obj.optSafeString("id").trim()
                val title = obj.optSafeString("title").trim()
                val activityKey = obj.optSafeString("activityKey").trim()
                if (id.isEmpty() || title.isEmpty() || activityKey.isEmpty() || !seenGoalIds.add(id)) continue
                goals.add(
                    GoalEntity(
                        id = id,
                        title = title,
                        activityKey = activityKey,
                        period = GoalPeriod.fromName(obj.optSafeString("period", GoalPeriod.WEEKLY.name)).name,
                        targetCount = obj.optSafeInt("targetCount", 1).coerceIn(1, 30),
                        isArchived = obj.optSafeBoolean("isArchived", false),
                        createdAt = obj.optSafeLong("createdAt", fallbackCreatedAt)
                    )
                )
            }
        }

        val reminders = mutableListOf<ReminderEntity>()
        if (remindersArray != null) {
            for (i in 0 until remindersArray.length()) {
                val obj = remindersArray.optJSONObject(i) ?: continue
                val label = obj.optSafeString("label", "Daily Check-in").trim().ifEmpty { "Daily Check-in" }
                reminders.add(
                    ReminderEntity(
                        id = 0L,
                        label = label,
                        hour = obj.optSafeInt("hour", 21).coerceIn(0, 23),
                        minute = obj.optSafeInt("minute", 0).coerceIn(0, 59),
                        isEnabled = obj.optSafeBoolean("isEnabled", true),
                        createdAt = obj.optSafeLong("createdAt", fallbackCreatedAt)
                    )
                )
            }
        }

        val entries = mutableListOf<DiaryEntry>()
        if (entriesArray != null) {
            for (i in 0 until entriesArray.length()) {
                val obj = entriesArray.optJSONObject(i) ?: continue
                val createdAt = obj.optSafeLong("createdAt", fallbackCreatedAt)
                    .let { if (it == 0L && obj.has("timestamp")) obj.optSafeLong("timestamp", fallbackCreatedAt) else it }
                val rawDate = obj.optSafeString("date").trim()
                val parsedDate = parseLenientDate(rawDate, fallbackEpochMs = if (obj.has("date")) 0L else createdAt)
                    ?: continue
                val normalizedCsv = obj.optStringListCsv("activitiesCsv", "activities")
                val normalizedTags = TagUtils.formatTagsCsv(
                    TagUtils.parseTagsCsv(obj.optStringListCsv("tagsCsv", "tags"))
                )
                val normalizedPhotos = obj.optStringListCsv("photoPathsCsv", "photoPaths")
                    .split(",")
                    .map { it.trim() }
                    .filter { it.isNotEmpty() && !it.contains("/") && !it.contains("\\") && !it.contains("..") }
                    .distinct()
                    .joinToString(",")
                val noteText = when {
                    obj.has("note") && !obj.isNull("note") -> obj.optSafeString("note", "")
                    obj.has("text") && !obj.isNull("text") -> obj.optSafeString("text", "")
                    obj.has("content") && !obj.isNull("content") -> obj.optSafeString("content", "")
                    obj.has("reflection") && !obj.isNull("reflection") -> obj.optSafeString("reflection", "")
                    else -> ""
                }.trim()
                entries.add(
                    DiaryEntry(
                        id = 0L,
                        date = parsedDate.toString(),
                        moodLevel = obj.optMoodLevel("moodLevel", "mood", 3),
                        activitiesCsv = normalizedCsv,
                        prompt = obj.optSafeString("prompt", ""),
                        note = noteText,
                        createdAt = createdAt,
                        photoPathsCsv = normalizedPhotos,
                        customMoodKey = obj.optSafeString("customMoodKey", "").trim(),
                        templateId = obj.optSafeString("templateId", "").trim(),
                        tagsCsv = normalizedTags
                    )
                )
            }
        }

        return BackupPayload(
            entries = entries,
            activities = activities,
            exportedAt = exportedAt,
            moods = moods,
            goals = goals,
            reminders = reminders
        )
    }

    private fun parseLenientDate(rawDate: String, fallbackEpochMs: Long): LocalDate? {
        if (rawDate.isNotEmpty()) {
            runCatching { LocalDate.parse(rawDate) }.getOrNull()?.let { return it }
            // Handle ISO-8601 timestamps like "2026-12-30T14:30:00Z"
            if (rawDate.length >= 10 && rawDate[4] == '-' && rawDate[7] == '-') {
                runCatching { LocalDate.parse(rawDate.substring(0, 10)) }.getOrNull()?.let { return it }
            }
            return null
        }
        return if (fallbackEpochMs > 0L) {
            runCatching {
                Instant.ofEpochMilli(fallbackEpochMs).atZone(ZoneId.systemDefault()).toLocalDate()
            }.getOrNull()
        } else {
            null
        }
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

    private fun JSONObject.optStringListCsv(primaryKey: String, fallbackArrayOrCsvKey: String): String {
        val primary = if (has(primaryKey) && !isNull(primaryKey)) opt(primaryKey) else null
        val raw = primary ?: if (has(fallbackArrayOrCsvKey) && !isNull(fallbackArrayOrCsvKey)) opt(fallbackArrayOrCsvKey) else null
        val tokens = when (raw) {
            is String -> raw.split(",")
            is JSONArray -> buildList {
                for (i in 0 until raw.length()) {
                    val item = raw.opt(i)
                    if (item is String) add(item)
                }
            }
            else -> emptyList()
        }
        return tokens.map { it.trim() }.filter { it.isNotEmpty() }.distinct().joinToString(",")
    }

    private fun JSONObject.optMoodLevel(primaryKey: String, fallbackKey: String, fallback: Int): Int {
        val raw = when {
            has(primaryKey) && !isNull(primaryKey) -> opt(primaryKey)
            has(fallbackKey) && !isNull(fallbackKey) -> opt(fallbackKey)
            else -> return fallback
        }
        val parsed = when (raw) {
            is Number -> raw.toDouble().let { if (it.isFinite()) it.toInt() else fallback }
            is String -> raw.trim().toIntOrNull()
                ?: Mood.entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) || it.label.equals(raw.trim(), ignoreCase = true) }?.level
                ?: fallback
            else -> fallback
        }
        return parsed.coerceIn(1, 5)
    }

    private fun JSONObject.optSafeColorHex(name: String, fallback: Long): Long {
        if (!has(name) || isNull(name)) return fallback
        return when (val raw = opt(name)) {
            is Long -> raw
            is Int -> raw.toLong()
            is Number -> raw.toDouble().let { if (it.isFinite()) it.toLong() else fallback }
            is String -> {
                val cleaned = raw.trim().removePrefix("#").removePrefix("0x").removePrefix("0X")
                when (cleaned.length) {
                    6 -> cleaned.toLongOrNull(16)?.or(0xFF000000L) ?: fallback
                    8 -> cleaned.toLongOrNull(16) ?: fallback
                    else -> cleaned.toLongOrNull() ?: fallback
                }
            }
            else -> fallback
        }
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
            is String -> raw.trim().toLongOrNull()
                ?: runCatching { Instant.parse(raw.trim()).toEpochMilli() }.getOrNull()
                ?: fallback
            else -> fallback
        }
    }

    private fun JSONObject.optSafeBoolean(name: String, fallback: Boolean): Boolean {
        if (!has(name) || isNull(name)) return fallback
        return when (val raw = opt(name)) {
            is Boolean -> raw
            is Number -> raw.toInt() != 0
            is String -> when {
                raw.trim().equals("true", ignoreCase = true) || raw.trim() == "1" -> true
                raw.trim().equals("false", ignoreCase = true) || raw.trim() == "0" -> false
                else -> fallback
            }
            else -> fallback
        }
    }
}
