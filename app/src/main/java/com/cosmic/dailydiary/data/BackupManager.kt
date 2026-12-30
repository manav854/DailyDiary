package com.cosmic.dailydiary.data

import org.json.JSONArray
import org.json.JSONObject

data class BackupPayload(
    val entries: List<DiaryEntry>,
    val activities: List<ActivityEntity>
)

object BackupManager {
    private const val BACKUP_VERSION = 2

    fun exportToJson(
        entries: List<DiaryEntry>,
        activities: List<ActivityEntity>
    ): String {
        val root = JSONObject()
        root.put("app", "Cosmic Daily Diary")
        root.put("version", BACKUP_VERSION)
        root.put("exportedAt", System.currentTimeMillis())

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

        return BackupPayload(entries = entries, activities = activities)
    }
}
