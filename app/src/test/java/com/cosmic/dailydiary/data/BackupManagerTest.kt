package com.cosmic.dailydiary.data

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupManagerTest {

    @Test
    fun exportAndImportRoundTrip_preservesEntriesActivitiesAndExportedAt() {
        val activities = listOf(
            ActivityEntity(
                key = "SLEEP",
                label = "Sleep",
                emoji = "😴",
                category = ActivityCategory.HEALTH.name,
                isDefault = true,
                sortOrder = 1
            ),
            ActivityEntity(
                key = "CUSTOM_123",
                label = "Stargazing",
                emoji = "🔭",
                category = ActivityCategory.HOBBIES.name,
                isDefault = false,
                sortOrder = 19
            )
        )
        val entries = listOf(
            DiaryEntry(
                id = 42L,
                date = "2026-12-29",
                moodLevel = 5,
                activitiesCsv = "SLEEP,CUSTOM_123",
                prompt = "What sparked curiosity?",
                note = "Saw Orion clearly from the roof.",
                createdAt = 1_767_000_000_000L
            ),
            DiaryEntry(
                id = 43L,
                date = "2026-12-30",
                moodLevel = 2,
                activitiesCsv = "",
                prompt = "Rough patch?",
                note = "Long day with quotes \"hello\" and\nnewline.",
                createdAt = 1_767_050_000_000L
            )
        )
        val exportedAt = 1_767_090_000_000L

        val json = BackupManager.exportToJson(entries, activities, exportedAt)
        val root = JSONObject(json)
        assertEquals("DailyDiary", root.getString("app"))
        assertEquals(6, root.getInt("version"))
        assertEquals(exportedAt, root.getLong("exportedAt"))

        val imported = BackupManager.importFromJson(json)
        assertEquals(exportedAt, imported.exportedAt)
        assertEquals(activities, imported.activities)
        assertEquals(2, imported.entries.size)
        // Imported entry IDs are reset to 0 so Room auto-generates fresh IDs on insert
        assertTrue(imported.entries.all { it.id == 0L })
        assertEquals(entries.map { it.copy(id = 0L) }, imported.entries)
    }

    @Test
    fun importFromJson_handlesV1StyleAndMissingOptionalFields() {
        val v1Json = """
            {
              "entries": [
                {
                  "date": "2024-02-29",
                  "moodLevel": 4
                }
              ]
            }
        """.trimIndent()

        val payload = BackupManager.importFromJson(v1Json)
        assertTrue(payload.activities.isEmpty())
        assertEquals(1, payload.entries.size)
        val entry = payload.entries.single()
        assertEquals(0L, entry.id)
        assertEquals("2024-02-29", entry.date)
        assertEquals(4, entry.moodLevel)
        assertEquals("", entry.activitiesCsv)
        assertEquals("", entry.prompt)
        assertEquals("", entry.note)
        assertEquals(0L, entry.createdAt)
        assertTrue(payload.exportedAt > 0L)
    }

    @Test
    fun importFromJson_usesExportedAtAsDeterministicFallbackCreatedAt() {
        val json = """
            {
              "exportedAt": 1700000000000,
              "entries": [
                { "date": "2026-12-25", "moodLevel": 5 }
              ]
            }
        """.trimIndent()

        val payload = BackupManager.importFromJson(json)
        assertEquals(1700000000000L, payload.exportedAt)
        assertEquals(1700000000000L, payload.entries.single().createdAt)
    }

    @Test(expected = IllegalArgumentException::class)
    fun importFromJson_missingEntriesAndActivities_throwsIllegalArgument() {
        BackupManager.importFromJson("""{ "app": "DailyDiary", "version": 2 }""")
    }

    @Test(expected = IllegalArgumentException::class)
    fun importFromJson_nonArrayEntries_throwsIllegalArgument() {
        BackupManager.importFromJson("""{ "entries": "not-an-array" }""")
    }

    @Test(expected = IllegalArgumentException::class)
    fun importFromJson_nonArrayActivities_throwsIllegalArgument() {
        BackupManager.importFromJson("""{ "activities": { "key": "SLEEP" } }""")
    }

    @Test(expected = Exception::class)
    fun importFromJson_malformedJson_throwsFailure() {
        BackupManager.importFromJson("{ not valid json")
    }

    @Test(expected = IllegalArgumentException::class)
    fun importFromJson_blankJson_throwsIllegalArgument() {
        BackupManager.importFromJson("   ")
    }

    @Test
    fun importFromJson_clampsOutOfRangeMoodLevelToOneThroughFive() {
        val json = """
            {
              "entries": [
                { "date": "2026-12-20", "moodLevel": -10 },
                { "date": "2026-12-21", "moodLevel": 0 },
                { "date": "2026-12-22", "moodLevel": 3 },
                { "date": "2026-12-23", "moodLevel": 9 },
                { "date": "2026-12-24" }
              ]
            }
        """.trimIndent()

        val levels = BackupManager.importFromJson(json).entries.map { it.moodLevel }
        assertEquals(listOf(1, 1, 3, 5, 3), levels)
    }

    @Test
    fun importFromJson_skipsBlankAndInvalidDates() {
        val json = """
            {
              "entries": [
                { "date": "", "moodLevel": 4 },
                { "date": "   ", "moodLevel": 4 },
                { "date": "not-a-date", "moodLevel": 4 },
                { "date": "2026-13-45", "moodLevel": 4 },
                { "date": "2026-02-29", "moodLevel": 4 },
                { "date": " 2026-12-30 ", "moodLevel": 5 }
              ]
            }
        """.trimIndent()

        val entries = BackupManager.importFromJson(json).entries
        assertEquals(listOf("2026-12-30"), entries.map { it.date })
        assertEquals(listOf(5), entries.map { it.moodLevel })
    }

    @Test
    fun importFromJson_skipsEmptyOrDuplicateActivitiesHandlesNullsAndNormalizesFields() {
        val json = """
            {
              "activities": [
                null,
                "invalid",
                { "key": "", "label": "Missing Key" },
                { "key": "   ", "label": "Blank Key" },
                { "key": "NO_LABEL", "label": "" },
                { "key": "NO_LABEL_2", "label": "   " },
                { "key": " YOGA ", "label": " Yoga ", "emoji": null, "category": " health " },
                { "key": "YOGA", "label": "Duplicate Yoga", "emoji": "X", "category": "WORK" }
              ],
              "entries": [
                null,
                "bad-entry",
                { "date": "2026-12-30", "moodLevel": 4, "activitiesCsv": " YOGA , , YOGA , SLEEP ", "prompt": null, "note": "  hello  " }
              ]
            }
        """.trimIndent()

        val payload = BackupManager.importFromJson(json)
        assertEquals(1, payload.activities.size)
        val activity = payload.activities.single()
        assertEquals("YOGA", activity.key)
        assertEquals("Yoga", activity.label)
        assertEquals("⭐", activity.emoji)
        assertEquals(ActivityCategory.HEALTH.name, activity.category)

        val entry = payload.entries.single()
        assertEquals("YOGA,SLEEP", entry.activitiesCsv)
        assertEquals("", entry.prompt)
        assertEquals("hello", entry.note)
    }

    @Test
    fun exportAndImport_emptyPayloadRoundTripsCleanly() {
        val json = BackupManager.exportToJson(emptyList(), emptyList(), exportedAt = 1234L)
        val payload = BackupManager.importFromJson(json)
        assertEquals(1234L, payload.exportedAt)
        assertTrue(payload.entries.isEmpty())
        assertTrue(payload.activities.isEmpty())
        assertTrue(payload.moods.isEmpty())
        assertTrue(payload.goals.isEmpty())
        assertTrue(payload.reminders.isEmpty())
    }

    @Test
    fun exportAndImportV3_roundTripsMoodsGoalsRemindersArchiveAndRichEntryFields() {
        val moods = listOf(
            MoodEntity(
                key = "FLOW",
                level = 5,
                label = "In Flow",
                iconKey = "awesome",
                colorHex = 0xFFFF8C42L,
                secondaryColorHex = 0xFFFFD166L,
                cosmicTag = "Orbital Peak",
                isDefault = false,
                isArchived = false,
                sortOrder = 6
            )
        )
        val activities = listOf(
            ActivityEntity(
                key = "CLEANING",
                label = "Cleaning",
                emoji = "🧹",
                category = ActivityCategory.CHORES.name,
                isDefault = true,
                sortOrder = 21,
                isArchived = true
            )
        )
        val goals = listOf(
            GoalEntity(
                id = "GOAL_1",
                title = "Exercise 4x/week",
                activityKey = "EXERCISE",
                period = GoalPeriod.WEEKLY.name,
                targetCount = 4,
                isArchived = false,
                createdAt = 5000L
            )
        )
        val reminders = listOf(
            ReminderEntity(
                id = 99L,
                label = "Evening Wrap",
                hour = 21,
                minute = 30,
                isEnabled = true,
                createdAt = 6000L
            )
        )
        val entries = listOf(
            DiaryEntry(
                id = 12L,
                date = "2026-12-30",
                moodLevel = 5,
                activitiesCsv = "CLEANING",
                prompt = "Gratitude?",
                note = "Spotless desk!",
                createdAt = 7000L,
                photoPathsCsv = "photo1.jpg,photo2.jpg",
                customMoodKey = "FLOW",
                templateId = WritingTemplate.GRATITUDE.name
            )
        )

        val json = BackupManager.exportToJson(
            entries = entries,
            activities = activities,
            exportedAt = 9000L,
            moods = moods,
            goals = goals,
            reminders = reminders
        )
        val imported = BackupManager.importFromJson(json)
        assertEquals(moods, imported.moods)
        assertEquals(activities, imported.activities)
        assertEquals(goals, imported.goals)
        // Reminder IDs reset to 0 on import so Room assigns fresh IDs
        assertEquals(listOf(reminders.single().copy(id = 0L)), imported.reminders)
        assertEquals(listOf(entries.single().copy(id = 0L)), imported.entries)
    }

    @Test
    fun importFromJson_stripsPhotoPathTraversalAndClampsGoalAndReminderBounds() {
        val json = """
            {
              "version": 3,
              "goals": [
                { "id": "G1", "title": "Read", "activityKey": "READING", "period": "invalid", "targetCount": 99 },
                { "id": "G1", "title": "Dup", "activityKey": "READING", "period": "DAILY", "targetCount": 2 }
              ],
              "reminders": [
                { "label": " ", "hour": 29, "minute": -4, "isEnabled": "true" }
              ],
              "entries": [
                {
                  "date": "2026-12-30",
                  "moodLevel": 4,
                  "photoPathsCsv": "valid.jpg,../secret.jpg,sub/dir.jpg,a\\b.jpg,valid.jpg",
                  "customMoodKey": " GOOD ",
                  "templateId": " MORNING "
                }
              ]
            }
        """.trimIndent()

        val payload = BackupManager.importFromJson(json)
        assertEquals(1, payload.goals.size)
        assertEquals(GoalPeriod.WEEKLY.name, payload.goals.single().period)
        assertEquals(30, payload.goals.single().targetCount)

        val rem = payload.reminders.single()
        assertEquals("Daily Check-in", rem.label)
        assertEquals(23, rem.hour)
        assertEquals(0, rem.minute)
        assertTrue(rem.isEnabled)

        val entry = payload.entries.single()
        assertEquals("valid.jpg", entry.photoPathsCsv)
        assertEquals("GOOD", entry.customMoodKey)
        assertEquals("MORNING", entry.templateId)
    }

    @Test
    fun importFromJson_handlesBomTopLevelArrayLegacyAliasesHexColorsAndUnknownKeys() {
        val arrayWithBom = "\uFEFF" + """
            [
              {
                "date": "2026-12-28T18:45:00Z",
                "mood": "RAD",
                "activities": ["SLEEP", "MUSIC", "SLEEP"],
                "content": "Legacy array entry",
                "timestamp": 1766947500000,
                "unknownExtraField": { "nested": true }
              }
            ]
        """.trimIndent()

        val arrayPayload = BackupManager.importFromJson(arrayWithBom)
        assertEquals(1, arrayPayload.entries.size)
        val arrEntry = arrayPayload.entries.single()
        assertEquals("2026-12-28", arrEntry.date)
        assertEquals(5, arrEntry.moodLevel)
        assertEquals("SLEEP,MUSIC", arrEntry.activitiesCsv)
        assertEquals("Legacy array entry", arrEntry.note)
        assertEquals(1766947500000L, arrEntry.createdAt)

        val lenientObj = "\uFEFF" + """
            {
              "futureField": 123,
              "moods": [
                {
                  "key": "COSMIC",
                  "label": "Cosmic",
                  "mood": "GOOD",
                  "colorHex": "#38D39F",
                  "secondaryColorHex": "0xFF7AEAC4",
                  "isArchived": 1
                }
              ],
              "entries": [
                {
                  "date": "2026-12-29",
                  "mood": "bad",
                  "text": "Using text alias",
                  "photoPaths": ["p1.jpg", "../bad.jpg"]
                }
              ]
            }
        """.trimIndent()
        val objPayload = BackupManager.importFromJson(lenientObj)
        val mood = objPayload.moods.single()
        assertEquals(4, mood.level)
        assertEquals(0xFF38D39FL, mood.colorHex)
        assertEquals(0xFF7AEAC4L, mood.secondaryColorHex)
        assertTrue(mood.isArchived)

        val entry = objPayload.entries.single()
        assertEquals(2, entry.moodLevel)
        assertEquals("Using text alias", entry.note)
        assertEquals("p1.jpg", entry.photoPathsCsv)
        assertEquals("", entry.tagsCsv)
    }

    @Test
    fun exportAndImportV4_roundTripsTagsAndDefaultsMissingTagsSafely() {
        val entries = listOf(
            DiaryEntry(
                id = 5L,
                date = "2027-01-01",
                moodLevel = 5,
                activitiesCsv = "EXERCISE",
                prompt = "New year?",
                note = "Fresh start #goals",
                createdAt = 10_000L,
                tagsCsv = "goals,gratitude"
            )
        )
        val json = BackupManager.exportToJson(entries, emptyList(), exportedAt = 11_000L)
        val imported = BackupManager.importFromJson(json)
        assertEquals("goals,gratitude", imported.entries.single().tagsCsv)

        val v3AndAliasJson = """
            {
              "version": 3,
              "entries": [
                { "date": "2026-12-20", "moodLevel": 4, "note": "Older v1.2 backup without tags" },
                { "date": "2026-12-21", "moodLevel": 5, "note": "Array alias", "tags": ["#Travel", "Family", "travel"] }
              ]
            }
        """.trimIndent()
        val legacyPayload = BackupManager.importFromJson(v3AndAliasJson)
        assertEquals("", legacyPayload.entries[0].tagsCsv)
        assertEquals("travel,family", legacyPayload.entries[1].tagsCsv)
    }

    @Test
    fun exportAndImportV5_roundTripsAudioMemoAndSanitizesTraversalPaths() {
        val entries = listOf(
            DiaryEntry(
                id = 9L,
                date = "2027-01-01",
                moodLevel = 4,
                activitiesCsv = "MUSIC",
                prompt = "Evening note",
                note = "Short memo",
                createdAt = 50_000L,
                photoPathsCsv = "a.jpg,b.jpg",
                tagsCsv = "voice",
                audioMemoPath = "memo_50000_abcd1234.m4a",
                audioDurationMs = 18_250L
            )
        )
        val json = BackupManager.exportToJson(entries, emptyList(), exportedAt = 51_000L)
        val imported = BackupManager.importFromJson(json)
        assertEquals("memo_50000_abcd1234.m4a", imported.entries.single().audioMemoPath)
        assertEquals(18_250L, imported.entries.single().audioDurationMs)

        val unsafeAndLegacyJson = """
            {
              "version": 5,
              "entries": [
                { "date": "2026-12-31", "moodLevel": 3, "note": "v1.3 entry without audio" },
                { "date": "2027-01-01", "moodLevel": 5, "note": "Traversal", "audioMemoPath": "../secret.m4a", "audioDurationMs": 9999 },
                { "date": "2027-01-02", "moodLevel": 5, "note": "Negative duration", "audioMemoPath": "ok.m4a", "audioDurationMs": -42 }
              ]
            }
        """.trimIndent()
        val parsed = BackupManager.importFromJson(unsafeAndLegacyJson).entries
        assertEquals("", parsed[0].audioMemoPath)
        assertEquals(0L, parsed[0].audioDurationMs)
        assertEquals("", parsed[1].audioMemoPath)
        assertEquals(0L, parsed[1].audioDurationMs)
        assertEquals("ok.m4a", parsed[2].audioMemoPath)
        assertEquals(0L, parsed[2].audioDurationMs)
    }

    @Test
    fun exportAndImportV6_roundTripsDeletedAtAndDefaultsLegacyToNull() {
        val trashedAt = 1_795_000_000_000L
        val entries = listOf(
            DiaryEntry(date = "2027-01-01", moodLevel = 5, activitiesCsv = "", prompt = "", note = "active", deletedAt = null),
            DiaryEntry(date = "2026-12-28", moodLevel = 2, activitiesCsv = "", prompt = "", note = "trashed", deletedAt = trashedAt)
        )
        val json = BackupManager.exportToJson(entries, emptyList(), exportedAt = 99_000L)
        val imported = BackupManager.importFromJson(json).entries.associateBy { it.note }
        assertEquals(null, imported["active"]?.deletedAt)
        assertEquals(trashedAt, imported["trashed"]?.deletedAt)

        val v5Json = """
            {
              "version": 5,
              "entries": [
                { "date": "2026-12-25", "moodLevel": 4, "note": "legacy" }
              ]
            }
        """.trimIndent()
        assertEquals(null, BackupManager.importFromJson(v5Json).entries.single().deletedAt)
    }
}
