package com.cosmic.dailydiary.data

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Mood
import androidx.compose.material.icons.rounded.MoodBad
import androidx.compose.material.icons.rounded.SentimentDissatisfied
import androidx.compose.material.icons.rounded.SentimentNeutral
import androidx.compose.material.icons.rounded.SentimentSatisfied
import androidx.compose.material.icons.rounded.SentimentVeryDissatisfied
import androidx.compose.material.icons.rounded.SentimentVerySatisfied
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import java.time.LocalDate
import kotlin.random.Random

enum class Mood(
    val level: Int,
    val label: String,
    val color: Color,
    val secondaryColor: Color,
    val icon: ImageVector,
    val cosmicTag: String
) {
    RAD(
        level = 5,
        label = "Rad",
        color = Color(0xFFFF8C42),
        secondaryColor = Color(0xFFFFD166),
        icon = Icons.Rounded.SentimentVerySatisfied,
        cosmicTag = "Supernova"
    ),
    GOOD(
        level = 4,
        label = "Good",
        color = Color(0xFF38D39F),
        secondaryColor = Color(0xFF7AEAC4),
        icon = Icons.Rounded.SentimentSatisfied,
        cosmicTag = "Bright Star"
    ),
    MEH(
        level = 3,
        label = "Meh",
        color = Color(0xFF4EA8DE),
        secondaryColor = Color(0xFF8CCCF2),
        icon = Icons.Rounded.SentimentNeutral,
        cosmicTag = "Drifting"
    ),
    BAD(
        level = 2,
        label = "Bad",
        color = Color(0xFFA663CC),
        secondaryColor = Color(0xFFC99AE4),
        icon = Icons.Rounded.SentimentDissatisfied,
        cosmicTag = "Nebula Fog"
    ),
    AWFUL(
        level = 1,
        label = "Awful",
        color = Color(0xFFEF476F),
        secondaryColor = Color(0xFFFF7B9B),
        icon = Icons.Rounded.SentimentVeryDissatisfied,
        cosmicTag = "Black Hole"
    );

    companion object {
        fun fromLevel(level: Int): Mood = entries.firstOrNull { it.level == level } ?: MEH

        fun fromAverage(avg: Double): Mood = when {
            !avg.isFinite() -> MEH
            avg >= 4.5 -> RAD
            avg >= 3.5 -> GOOD
            avg >= 2.5 -> MEH
            avg >= 1.5 -> BAD
            else -> AWFUL
        }
    }
}

object MoodIconCatalog {
    val entries: List<Pair<String, ImageVector>> = listOf(
        "very_satisfied" to Icons.Rounded.SentimentVerySatisfied,
        "satisfied" to Icons.Rounded.SentimentSatisfied,
        "neutral" to Icons.Rounded.SentimentNeutral,
        "dissatisfied" to Icons.Rounded.SentimentDissatisfied,
        "very_dissatisfied" to Icons.Rounded.SentimentVeryDissatisfied,
        "mood" to Icons.Rounded.Mood,
        "mood_bad" to Icons.Rounded.MoodBad,
        "awesome" to Icons.Rounded.AutoAwesome,
        "sunny" to Icons.Rounded.WbSunny,
        "favorite" to Icons.Rounded.Favorite,
        "fire" to Icons.Rounded.LocalFireDepartment,
        "bolt" to Icons.Rounded.Bolt,
        "spa" to Icons.Rounded.Spa,
        "bedtime" to Icons.Rounded.Bedtime,
        "cloud" to Icons.Rounded.Cloud
    )

    val colorSwatches: List<Pair<Long, Long>> = listOf(
        0xFFFF8C42L to 0xFFFFD166L, // Coral / Gold
        0xFFFFD166L to 0xFFFFEA99L, // Warm Gold
        0xFF38D39FL to 0xFF7AEAC4L, // Mint Green
        0xFF2EC4B6L to 0xFF80E5DCL, // Cosmic Teal
        0xFF4EA8DEL to 0xFF8CCCF2L, // Sky Blue
        0xFF5E60CEL to 0xFF9C9EEDL, // Indigo Star
        0xFFA663CCL to 0xFFC99AE4L, // Warm Purple
        0xFFEF476FL to 0xFFFF7B9BL, // Crimson
        0xFFE07A5FL to 0xFFF2A68FL, // Terracotta
        0xFF81B29AL to 0xFFB5D4C5L  // Sage
    )

    fun iconForKey(key: String): ImageVector =
        entries.firstOrNull { it.first.equals(key.trim(), ignoreCase = true) }?.second
            ?: Icons.Rounded.SentimentNeutral
}

object DefaultMoods {
    val list: List<MoodEntity> = listOf(
        MoodEntity(
            key = "RAD",
            level = 5,
            label = "Rad",
            iconKey = "very_satisfied",
            colorHex = 0xFFFF8C42L,
            secondaryColorHex = 0xFFFFD166L,
            cosmicTag = "Supernova",
            isDefault = true,
            isArchived = false,
            sortOrder = 1
        ),
        MoodEntity(
            key = "GOOD",
            level = 4,
            label = "Good",
            iconKey = "satisfied",
            colorHex = 0xFF38D39FL,
            secondaryColorHex = 0xFF7AEAC4L,
            cosmicTag = "Bright Star",
            isDefault = true,
            isArchived = false,
            sortOrder = 2
        ),
        MoodEntity(
            key = "MEH",
            level = 3,
            label = "Meh",
            iconKey = "neutral",
            colorHex = 0xFF4EA8DEL,
            secondaryColorHex = 0xFF8CCCF2L,
            cosmicTag = "Drifting",
            isDefault = true,
            isArchived = false,
            sortOrder = 3
        ),
        MoodEntity(
            key = "BAD",
            level = 2,
            label = "Bad",
            iconKey = "dissatisfied",
            colorHex = 0xFFA663CCL,
            secondaryColorHex = 0xFFC99AE4L,
            cosmicTag = "Nebula Fog",
            isDefault = true,
            isArchived = false,
            sortOrder = 4
        ),
        MoodEntity(
            key = "AWFUL",
            level = 1,
            label = "Awful",
            iconKey = "very_dissatisfied",
            colorHex = 0xFFEF476FL,
            secondaryColorHex = 0xFFFF7B9BL,
            cosmicTag = "Black Hole",
            isDefault = true,
            isArchived = false,
            sortOrder = 5
        )
    )

    fun defaultForKey(key: String): MoodEntity? =
        list.firstOrNull { it.key == key }

    fun isModifiedDefault(mood: MoodEntity): Boolean {
        if (!mood.isDefault) return false
        val original = defaultForKey(mood.key) ?: return false
        return mood != original
    }
}

enum class WritingTemplate(
    val label: String,
    val emoji: String,
    val promptText: String,
    val starterText: String
) {
    KURZGESAGT(
        label = "Cosmic Prompt",
        emoji = "🪐",
        promptText = "",
        starterText = ""
    ),
    GRATITUDE(
        label = "3-Thing Gratitude",
        emoji = "🙏",
        promptText = "Name three tiny things in your corner of the universe that made today brighter.",
        starterText = "1. \n2. \n3. "
    ),
    MORNING(
        label = "Morning Intention",
        emoji = "🌅",
        promptText = "Set a calm, intentional orbit for the day ahead.",
        starterText = "• Today's main focus: \n• One kind thing I'll do: \n• I'm looking forward to: "
    ),
    NIGHT(
        label = "Night Reflection",
        emoji = "🌙",
        promptText = "Unpack today and gently set down anything unfinished before sleep.",
        starterText = "• Best moment: \n• What drained my energy: \n• Letting go of: \n• Tomorrow's 1% step: "
    );

    companion object {
        fun fromName(name: String?): WritingTemplate =
            entries.firstOrNull { it.name.equals(name?.trim(), ignoreCase = true) } ?: KURZGESAGT
    }
}

enum class ActivityCategory(val label: String, val emoji: String) {
    HEALTH("Health", "🌿"),
    SLEEP("Sleep", "😴"),
    SOCIAL("Social", "💬"),
    WORK("Work", "🚀"),
    HOBBIES("Hobbies", "✨"),
    CHORES("Chores", "🧹");

    companion object {
        fun fromName(name: String): ActivityCategory {
            val normalized = name.trim()
            return entries.firstOrNull { it.name.equals(normalized, ignoreCase = true) } ?: HOBBIES
        }
    }
}

object DefaultActivities {
    val list: List<ActivityEntity> = listOf(
        // Health
        ActivityEntity(key = "EXERCISE", label = "Exercise", emoji = "🏃", category = ActivityCategory.HEALTH.name, isDefault = true, sortOrder = 1),
        ActivityEntity(key = "WATER", label = "Hydrate", emoji = "💧", category = ActivityCategory.HEALTH.name, isDefault = true, sortOrder = 2),
        ActivityEntity(key = "MEDITATE", label = "Meditate", emoji = "🧘", category = ActivityCategory.HEALTH.name, isDefault = true, sortOrder = 3),
        ActivityEntity(key = "HEALTHY_MEAL", label = "Good Meal", emoji = "🥗", category = ActivityCategory.HEALTH.name, isDefault = true, sortOrder = 4),
        // Sleep
        ActivityEntity(key = "SLEEP", label = "Good Sleep", emoji = "😴", category = ActivityCategory.SLEEP.name, isDefault = true, sortOrder = 5),
        ActivityEntity(key = "EARLY_BED", label = "Early Bed", emoji = "🌙", category = ActivityCategory.SLEEP.name, isDefault = true, sortOrder = 6),
        ActivityEntity(key = "NAP", label = "Nap", emoji = "💤", category = ActivityCategory.SLEEP.name, isDefault = true, sortOrder = 7),
        // Social
        ActivityEntity(key = "FRIENDS", label = "Friends", emoji = "👥", category = ActivityCategory.SOCIAL.name, isDefault = true, sortOrder = 8),
        ActivityEntity(key = "FAMILY", label = "Family", emoji = "🏡", category = ActivityCategory.SOCIAL.name, isDefault = true, sortOrder = 9),
        ActivityEntity(key = "DATE", label = "Date", emoji = "❤️", category = ActivityCategory.SOCIAL.name, isDefault = true, sortOrder = 10),
        ActivityEntity(key = "CALL", label = "Call", emoji = "📞", category = ActivityCategory.SOCIAL.name, isDefault = true, sortOrder = 11),
        // Work
        ActivityEntity(key = "WORK", label = "Work", emoji = "💼", category = ActivityCategory.WORK.name, isDefault = true, sortOrder = 12),
        ActivityEntity(key = "STUDY", label = "Study", emoji = "📚", category = ActivityCategory.WORK.name, isDefault = true, sortOrder = 13),
        ActivityEntity(key = "CODING", label = "Deep Work", emoji = "💻", category = ActivityCategory.WORK.name, isDefault = true, sortOrder = 14),
        ActivityEntity(key = "MEETING", label = "Meetings", emoji = "📅", category = ActivityCategory.WORK.name, isDefault = true, sortOrder = 15),
        // Hobbies
        ActivityEntity(key = "GAMING", label = "Gaming", emoji = "🎮", category = ActivityCategory.HOBBIES.name, isDefault = true, sortOrder = 16),
        ActivityEntity(key = "MUSIC", label = "Music", emoji = "🎧", category = ActivityCategory.HOBBIES.name, isDefault = true, sortOrder = 17),
        ActivityEntity(key = "READING", label = "Reading", emoji = "📖", category = ActivityCategory.HOBBIES.name, isDefault = true, sortOrder = 18),
        ActivityEntity(key = "RELAX", label = "Relax", emoji = "🛋️", category = ActivityCategory.HOBBIES.name, isDefault = true, sortOrder = 19),
        ActivityEntity(key = "CREATIVE", label = "Create", emoji = "🎨", category = ActivityCategory.HOBBIES.name, isDefault = true, sortOrder = 20),
        // Chores
        ActivityEntity(key = "CLEANING", label = "Cleaning", emoji = "🧹", category = ActivityCategory.CHORES.name, isDefault = true, sortOrder = 21),
        ActivityEntity(key = "COOKING", label = "Cooking", emoji = "🍳", category = ActivityCategory.CHORES.name, isDefault = true, sortOrder = 22),
        ActivityEntity(key = "ERRANDS", label = "Errands", emoji = "🛒", category = ActivityCategory.CHORES.name, isDefault = true, sortOrder = 23),
        ActivityEntity(key = "LAUNDRY", label = "Laundry", emoji = "🧺", category = ActivityCategory.CHORES.name, isDefault = true, sortOrder = 24)
    )

    val emojiChoices: List<String> = listOf(
        "⭐", "🔥", "⚡", "🌱", "☀️", "🌙", "☕", "🍵",
        "🚶", "🚴", "🏋️", "🏊", "🧠", "✍️", "🎵", "🎬",
        "📷", "🧩", "🍳", "🛒", "🧹", "🧺", "🐶", "🐱",
        "🌳", "✈️", "🚗", "💰", "🎯", "🛠️", "🧪", "🪐",
        "🎁", "💤", "😴", "🛁", "🧘", "📖", "🎮", "🪴"
    )
}

object CosmicPrompts {
    val all: List<String> = listOf(
        "Out of 8 billion humans on this pale blue dot, what tiny moment made today worth living?",
        "If today were a short Kurzgesagt video, what would its title be and what was the plot twist?",
        "What is one small thing you are genuinely grateful for in your corner of the universe right now?",
        "Which habit gave your future self the biggest boost today—even if it was just 1%?",
        "What drained your energy like a rogue black hole today, and how can you protect your orbit tomorrow?",
        "If you could send a two-sentence message to yourself one year ago, what would you say?",
        "What surprised you today—something curious, funny, or unexpectedly kind?",
        "Who or what reminded you today that you don't have to carry everything alone?",
        "What is one unfinished thought from today that you want to gently set down before sleep?",
        "If you zoomed out 10,000 light-years, which worry from today would shrink to dust?",
        "What made you feel even a little bit proud, curious, or alive today?",
        "What simple pleasure—a sound, a meal, a breeze—anchored you in the present moment?",
        "You are made of stardust contemplating itself. What fascinated your curiosity today?",
        "Which tiny act of kindness did you give or receive that rippled further than you might think?",
        "If you had to bottle one feeling from today to open on a rainy week, which would it be?",
        "What assumption did you catch yourself making today—and could a gentler explanation be true?",
        "In the grand story of your life, what kind of chapter was today: building, resting, or turning a page?",
        "What part of your environment—a room, a song, a view—helped your mind breathe easier today?",
        "What is one thing you did today purely because you enjoy it, not because it was productive?",
        "If future-you looked back at this exact week, what would they thank you for noticing?",
        "What tiny win deserves a confetti cannon even though nobody else saw it happen?",
        "Which sensory detail from today do you want to remember a year from now?",
        "Where did your attention wander most today, and did that feel nourishing or exhausting?",
        "What question lingered in the back of your mind today that you'd love to explore?",
        "If your energy today were a planet's weather, what was the forecast from morning to night?",
        "What is one boundary you honored—or wish you had honored—today?",
        "What made you smile without trying today?",
        "Who in your life makes the universe feel a little warmer, and have you told them lately?",
        "What fear felt loud today, and what is one tiny step that shrinks it by 5%?",
        "What ordinary object or convenience around you would blow a 19th-century scientist's mind?",
        "Which moment today tested your patience, and how did you handle the turbulence?",
        "What song, idea, or conversation shifted your mood the most today?",
        "If you could replay just ten minutes of today in slow motion, which ten would you pick?",
        "What is something your body did for you today that you usually take for granted?",
        "What would make tomorrow feel 10% calmer, lighter, or more meaningful than today?",
        "On a cosmic timescale, right now is astonishingly rare. What feels most alive in your life right now?"
    )

    fun promptForDate(date: LocalDate = LocalDate.now()): String {
        val index = (date.toEpochDay() % all.size).toInt().let { if (it < 0) it + all.size else it }
        return all[index]
    }

    fun randomPrompt(excluding: String): String {
        val candidates = all.filter { it != excluding }
        return if (candidates.isEmpty()) all.first() else candidates[Random.nextInt(candidates.size)]
    }
}
