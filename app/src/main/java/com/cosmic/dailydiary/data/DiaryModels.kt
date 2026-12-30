package com.cosmic.dailydiary.data

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Book
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.SentimentDissatisfied
import androidx.compose.material.icons.rounded.SentimentNeutral
import androidx.compose.material.icons.rounded.SentimentSatisfied
import androidx.compose.material.icons.rounded.SentimentVeryDissatisfied
import androidx.compose.material.icons.rounded.SentimentVerySatisfied
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Work
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import java.time.LocalDate

enum class Mood(
    val level: Int,
    val label: String,
    val color: Color,
    val icon: ImageVector,
    val cosmicTag: String
) {
    RAD(
        level = 5,
        label = "Rad",
        color = Color(0xFF4CE0B3),
        icon = Icons.Rounded.SentimentVerySatisfied,
        cosmicTag = "Supernova"
    ),
    GOOD(
        level = 4,
        label = "Good",
        color = Color(0xFFFFD166),
        icon = Icons.Rounded.SentimentSatisfied,
        cosmicTag = "Bright Star"
    ),
    MEH(
        level = 3,
        label = "Meh",
        color = Color(0xFF8ECAE6),
        icon = Icons.Rounded.SentimentNeutral,
        cosmicTag = "Drifting"
    ),
    BAD(
        level = 2,
        label = "Bad",
        color = Color(0xFFFF9F68),
        icon = Icons.Rounded.SentimentDissatisfied,
        cosmicTag = "Cloudy Orbit"
    ),
    AWFUL(
        level = 1,
        label = "Awful",
        color = Color(0xFFFF5D8F),
        icon = Icons.Rounded.SentimentVeryDissatisfied,
        cosmicTag = "Black Hole"
    );

    companion object {
        fun fromLevel(level: Int): Mood = entries.firstOrNull { it.level == level } ?: MEH
    }
}

enum class ActivityType(
    val label: String,
    val icon: ImageVector
) {
    WORK("Work", Icons.Rounded.Work),
    SLEEP("Sleep", Icons.Rounded.Bedtime),
    FRIENDS("Friends", Icons.Rounded.Groups),
    EXERCISE("Exercise", Icons.Rounded.FitnessCenter),
    GAMING("Gaming", Icons.Rounded.SportsEsports),
    STUDY("Study", Icons.Rounded.Book),
    MUSIC("Music", Icons.Rounded.MusicNote),
    RELAX("Relax", Icons.Rounded.SelfImprovement)
}

object CosmicPrompts {
    private val prompts = listOf(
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
        "What simple pleasure—a sound, a meal, a breeze—anchored you in the present moment?"
    )

    fun promptForDate(date: LocalDate = LocalDate.now()): String {
        val index = (date.toEpochDay() % prompts.size).toInt().let { if (it < 0) it + prompts.size else it }
        return prompts[index]
    }
}
