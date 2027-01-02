package com.cosmic.dailydiary.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ShowChart
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cosmic.dailydiary.data.Mood
import com.cosmic.dailydiary.ui.ActivityCorrelation
import com.cosmic.dailydiary.ui.MilestoneBadge
import com.cosmic.dailydiary.ui.StatsUiState
import com.cosmic.dailydiary.ui.TrendPoint
import com.cosmic.dailydiary.ui.components.EmptyStateCard
import com.cosmic.dailydiary.ui.components.GlassCard
import com.cosmic.dailydiary.ui.components.GlassPillSurface
import com.cosmic.dailydiary.ui.components.rememberCurrentDate
import com.cosmic.dailydiary.ui.theme.FlameTextLight
import com.cosmic.dailydiary.ui.theme.LocalAccentColor
import com.cosmic.dailydiary.ui.theme.LocalDiaryPalette
import com.cosmic.dailydiary.ui.theme.MoodOnColor
import com.cosmic.dailydiary.ui.theme.MoodRadCoral
import com.cosmic.dailydiary.ui.theme.MoodRadGold
import com.cosmic.dailydiary.ui.theme.TabularNumerals
import com.cosmic.dailydiary.ui.theme.readableColor
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StatsScreen(
    stats: StatsUiState,
    onStartWriting: (() -> Unit)? = null,
    bottomContentPadding: Dp = 116.dp,
    modifier: Modifier = Modifier
) {
    val accent = LocalAccentColor.current
    val palette = LocalDiaryPalette.current
    val today = rememberCurrentDate()
    val scrollState = rememberScrollState()
    var heatmapMode by remember { mutableStateOf("YEAR") } // YEAR or MONTH
    var trendRange by remember { mutableStateOf("30D") } // 7D, 30D, MONTH
    var selectedInsightMood by remember { mutableStateOf(Mood.RAD) }
    var inspectedPixel by remember { mutableStateOf<Pair<LocalDate, Float?>?>(null) }

    val availableInsightMoods = remember(stats.topActivitiesByMood) {
        Mood.entries.filter { stats.topActivitiesByMood.containsKey(it) }
    }
    val activeInsightMood = if (selectedInsightMood in availableInsightMoods) {
        selectedInsightMood
    } else {
        availableInsightMoods.firstOrNull()
    }

    val streakTextColor = if (palette.isDark) MoodRadCoral else FlameTextLight
    val unlockedCount = remember(stats.milestones) { stats.milestones.count { it.unlocked } }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .statusBarsPadding()
            .padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column {
            Text("INSIGHTS", style = MaterialTheme.typography.labelMedium, color = accent)
            Text("Cosmic Stats", style = MaterialTheme.typography.displaySmall, color = palette.textPrimary)
        }

        if (stats.totalEntries == 0) {
            EmptyStateCard(
                icon = Icons.Rounded.Insights,
                title = "Your insights will bloom here",
                message = "Log your first mood, note, or activity to unlock streak tracking, mood trends, and habit correlations.",
                tint = accent,
                actionLabel = if (onStartWriting != null) "Write your first entry" else null,
                actionIcon = if (onStartWriting != null) Icons.Rounded.EditNote else null,
                onAction = onStartWriting
            )
        }

        // Asymmetric Bento KPI Row
        Row(
            modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            GlassCard(
                modifier = Modifier.weight(1.12f).fillMaxHeight(),
                shape = RoundedCornerShape(28.dp),
                accentTint = MoodRadCoral,
                contentPadding = 16.dp
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(MoodRadCoral, MoodRadGold))),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.LocalFireDepartment, contentDescription = null, tint = MoodOnColor, modifier = Modifier.size(22.dp))
                }
                Text(
                    text = "${stats.currentStreak}d",
                    style = MaterialTheme.typography.displaySmall.copy(fontFeatureSettings = TabularNumerals),
                    color = streakTextColor
                )
                Text("Current Streak", style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary, fontWeight = FontWeight.SemiBold)
                Text(
                    text = "Best: ${stats.longestStreak} days",
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = TabularNumerals),
                    color = palette.textMuted
                )
            }

            val avgMoodEnum = if (stats.totalEntries > 0 && stats.averageMood.isFinite()) {
                Mood.fromAverage(stats.averageMood.toDouble())
            } else null
            val avgBaseColor = avgMoodEnum?.color ?: accent
            val avgTextColor = avgMoodEnum?.readableColor(palette.isDark) ?: accent

            GlassCard(
                modifier = Modifier.weight(0.92f).fillMaxHeight(),
                shape = RoundedCornerShape(24.dp),
                accentTint = avgBaseColor,
                contentPadding = 16.dp
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(avgBaseColor.copy(alpha = 0.22f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(avgMoodEnum?.icon ?: Icons.Rounded.Star, contentDescription = null, tint = avgTextColor, modifier = Modifier.size(22.dp))
                }
                Text(
                    text = if (stats.totalEntries > 0 && stats.averageMood.isFinite()) {
                        String.format(Locale.getDefault(), "%.1f", stats.averageMood)
                    } else "—",
                    style = MaterialTheme.typography.displaySmall.copy(fontFeatureSettings = TabularNumerals),
                    color = avgTextColor
                )
                Text(
                    text = avgMoodEnum?.let { "Avg: ${it.label}" } ?: "Average Mood",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textPrimary,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "${stats.totalEntries} entries · ${stats.totalDaysLogged} days",
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = TabularNumerals),
                    color = palette.textMuted
                )
            }
        }

        // Mood Trend Line Chart (7D / 30D / Month)
        GlassCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f).padding(end = 6.dp)
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ShowChart, contentDescription = null, tint = accent)
                    Text("Mood Trend", style = MaterialTheme.typography.titleLarge, color = palette.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf("7D" to "7D", "30D" to "30D", "MONTH" to "Mo").forEach { (key, label) ->
                        val selected = trendRange == key
                        Surface(
                            color = if (selected) accent else palette.glassChipFill,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.clickable { trendRange = key }
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) palette.onAccent else palette.textSecondary,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            val points = when (trendRange) {
                "7D" -> stats.trend7Days
                "MONTH" -> stats.trendMonth
                else -> stats.trend30Days
            }
            MoodTrendLineChart(points = points, accentColor = accent)
        }

        // Year in Pixels (12×31 interactive!) / Monthly Heatmap
        GlassCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                ) {
                    Icon(Icons.Rounded.GridView, contentDescription = null, tint = accent)
                    Text(
                        text = if (heatmapMode == "YEAR") "Year in Pixels" else "Month Heatmap",
                        style = MaterialTheme.typography.titleLarge,
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("YEAR" to "Year", "MONTH" to "Month").forEach { (key, label) ->
                        val selected = heatmapMode == key
                        Surface(
                            color = if (selected) accent else palette.glassChipFill,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.clickable { heatmapMode = key }
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) palette.onAccent else palette.textSecondary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            if (heatmapMode == "YEAR") {
                YearInPixelsGrid(
                    year = today.year,
                    dayAverages = stats.dayAverages,
                    onTapPixel = { date, avg -> inspectedPixel = date to avg }
                )
            } else {
                MonthlyHeatmapGrid(
                    month = YearMonth.from(today),
                    dayAverages = stats.dayAverages,
                    onTapPixel = { date, avg -> inspectedPixel = date to avg }
                )
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Mood.entries.reversed().forEach { mood ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Box(modifier = Modifier.size(9.dp).clip(RoundedCornerShape(3.dp)).background(mood.color))
                        Text(mood.label, style = MaterialTheme.typography.labelMedium, color = palette.textMuted, maxLines = 1)
                    }
                }
            }
        }

        // Activity-Mood Correlation
        if (stats.positiveCorrelations.isNotEmpty() || stats.negativeCorrelations.isNotEmpty()) {
            GlassCard {
                Text("Activity–Mood Correlation", style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
                Text(
                    text = "Activities linked to higher vs. lower moods relative to your average",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary
                )

                if (stats.positiveCorrelations.isNotEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.AutoMirrored.Rounded.TrendingUp, contentDescription = null, tint = Mood.GOOD.readableColor(palette.isDark), modifier = Modifier.size(18.dp))
                        Text("MOOD BOOSTERS", style = MaterialTheme.typography.labelMedium, color = Mood.GOOD.readableColor(palette.isDark))
                    }
                    stats.positiveCorrelations.forEach { corr ->
                        CorrelationRow(corr = corr, isPositive = true)
                    }
                }

                if (stats.negativeCorrelations.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.AutoMirrored.Rounded.TrendingDown, contentDescription = null, tint = Mood.AWFUL.readableColor(palette.isDark), modifier = Modifier.size(18.dp))
                        Text("ASSOCIATED WITH LOWER MOODS", style = MaterialTheme.typography.labelMedium, color = Mood.AWFUL.readableColor(palette.isDark))
                    }
                    stats.negativeCorrelations.forEach { corr ->
                        CorrelationRow(corr = corr, isPositive = false)
                    }
                }
            }
        }

        // Mood Breakdown Animated Bars
        GlassCard {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.AutoGraph, contentDescription = null, tint = accent)
                Text("Mood Breakdown", style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
            }

            val maxCount = (stats.moodCounts.values.maxOrNull() ?: 1).coerceAtLeast(1)
            Mood.entries.forEach { mood ->
                val count = stats.moodCounts[mood] ?: 0
                val targetFraction = if (stats.totalEntries == 0) 0f else (count.toFloat() / maxCount.toFloat()).coerceIn(0f, 1f)
                val percent = if (stats.totalEntries == 0) 0 else ((count * 100f) / stats.totalEntries).toInt().coerceIn(0, 100)
                val animatedFraction by animateFloatAsState(
                    targetValue = targetFraction,
                    animationSpec = tween(durationMillis = 550),
                    label = "bar_${mood.name}"
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(mood.icon, contentDescription = mood.label, tint = mood.readableColor(palette.isDark), modifier = Modifier.size(22.dp))
                    Text(mood.label, style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary, maxLines = 1, modifier = Modifier.width(48.dp))
                    Box(modifier = Modifier.weight(1f).height(14.dp).clip(RoundedCornerShape(50)).background(palette.glassChipFill)) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(animatedFraction.coerceIn(0f, 1f))
                                .clip(RoundedCornerShape(50))
                                .background(Brush.horizontalGradient(listOf(mood.color, mood.secondaryColor)))
                        )
                    }
                    Text("$count ($percent%)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = palette.textSecondary, textAlign = TextAlign.End, maxLines = 1, softWrap = false, modifier = Modifier.width(62.dp))
                }
            }
        }

        // Activity Frequency Counter
        if (stats.activityFrequencies.isNotEmpty()) {
            GlassCard {
                Text("Activity Frequency", style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
                val maxAct = (stats.activityFrequencies.maxOfOrNull { it.count } ?: 1).coerceAtLeast(1)
                stats.activityFrequencies.take(10).forEach { insight ->
                    val frac = (insight.count.toFloat() / maxAct.toFloat()).coerceIn(0f, 1f)
                    val animFrac by animateFloatAsState(frac, tween(450), label = "freq_${insight.activity.key}")
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "${insight.activity.emoji} ${insight.activity.label}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.width(106.dp)
                        )
                        Box(modifier = Modifier.weight(1f).height(10.dp).clip(RoundedCornerShape(50)).background(palette.glassChipFill)) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(animFrac)
                                    .clip(RoundedCornerShape(50))
                                    .background(accent)
                            )
                        }
                        Text("${insight.count}×", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = accent, textAlign = TextAlign.End, modifier = Modifier.width(34.dp))
                    }
                }
            }
        }

        // Top Activities by Mood
        if (availableInsightMoods.isNotEmpty() && activeInsightMood != null) {
            GlassCard(accentTint = activeInsightMood.color) {
                Text("Top Activities by Mood", style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    availableInsightMoods.forEach { mood ->
                        val selected = mood == activeInsightMood
                        Surface(
                            color = if (selected) mood.color else palette.glassChipFill,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.clickable { selectedInsightMood = mood }
                        ) {
                            Text(
                                text = mood.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) MoodOnColor else palette.textSecondary,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
                val activeCountColor = activeInsightMood.readableColor(palette.isDark)
                stats.topActivitiesByMood[activeInsightMood].orEmpty().forEach { insight ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(palette.glassChipFill)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("${insight.activity.emoji}  ${insight.activity.label}", style = MaterialTheme.typography.bodyLarge, color = palette.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(end = 8.dp))
                        Text("${insight.count}×", style = MaterialTheme.typography.titleMedium, color = activeCountColor, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Milestone Badges Grid
        if (stats.milestones.isNotEmpty()) {
            GlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = MoodRadGold)
                        Text("Milestones", style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
                    }
                    GlassPillSurface(accentTint = accent) {
                        Text(
                            text = "$unlockedCount / ${stats.milestones.size}",
                            style = MaterialTheme.typography.labelMedium,
                            color = accent,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    maxItemsInEachRow = 3,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    stats.milestones.forEach { badge ->
                        MilestoneTile(badge = badge, modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }

    inspectedPixel?.let { (date, avg) ->
        val dateText = date.format(DateTimeFormatter.ofPattern("EEE, MMM d, yyyy"))
        AlertDialog(
            onDismissRequest = { inspectedPixel = null },
            containerColor = palette.surface,
            titleContentColor = palette.textPrimary,
            textContentColor = palette.textSecondary,
            title = { Text(dateText, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    if (avg != null) {
                        val mood = Mood.fromAverage(avg.toDouble())
                        "Average mood: ${mood.label} (${String.format(Locale.getDefault(), "%.2f", avg)} / 5.0)"
                    } else {
                        "No entries logged on this day."
                    }
                )
            },
            confirmButton = {
                TextButton(onClick = { inspectedPixel = null }) {
                    Text("Close", color = accent)
                }
            }
        )
    }
}

@Composable
private fun CorrelationRow(
    corr: ActivityCorrelation,
    isPositive: Boolean
) {
    val palette = LocalDiaryPalette.current
    val deltaColor = if (isPositive) Mood.GOOD.readableColor(palette.isDark) else Mood.AWFUL.readableColor(palette.isDark)
    val sign = if (corr.deltaFromAverage >= 0f) "+" else ""
    val total = corr.totalEntries.coerceAtLeast(1).toFloat()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(palette.glassChipFill)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "${corr.activity.emoji} ${corr.activity.label} (${corr.totalEntries})",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textPrimary,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(end = 8.dp)
            )
            Text(
                text = "${String.format(Locale.getDefault(), "%.1f", corr.averageMood)} ($sign${String.format(Locale.getDefault(), "%.1f", corr.deltaFromAverage)})",
                style = MaterialTheme.typography.labelMedium,
                color = deltaColor,
                fontWeight = FontWeight.Bold
            )
        }
        // Positive / Neutral / Negative stacked bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(50))
        ) {
            if (corr.positiveCount > 0) {
                Box(modifier = Modifier.weight(corr.positiveCount / total).fillMaxHeight().background(Mood.GOOD.color))
            }
            if (corr.neutralCount > 0) {
                Box(modifier = Modifier.weight(corr.neutralCount / total).fillMaxHeight().background(Mood.MEH.color))
            }
            if (corr.negativeCount > 0) {
                Box(modifier = Modifier.weight(corr.negativeCount / total).fillMaxHeight().background(Mood.AWFUL.color))
            }
        }
    }
}

@Composable
private fun MilestoneTile(
    badge: MilestoneBadge,
    modifier: Modifier = Modifier
) {
    val palette = LocalDiaryPalette.current
    val accent = LocalAccentColor.current
    val progress = if (badge.target <= 0) 1f else (badge.current.toFloat() / badge.target.toFloat()).coerceIn(0f, 1f)

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(if (badge.unlocked) accent.copy(alpha = if (palette.isDark) 0.18f else 0.12f) else palette.glassChipFill)
            .border(
                BorderStroke(
                    width = if (badge.unlocked) 1.2.dp else 0.5.dp,
                    color = if (badge.unlocked) accent.copy(alpha = 0.65f) else palette.borderSubtle
                ),
                RoundedCornerShape(16.dp)
            )
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = badge.emoji,
            fontSize = 24.sp,
            modifier = if (badge.unlocked) Modifier else Modifier.background(Color.Transparent)
        )
        Text(
            text = badge.title,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = if (badge.unlocked) palette.textPrimary else palette.textMuted,
            textAlign = TextAlign.Center,
            maxLines = 2,
            lineHeight = 13.sp,
            overflow = TextOverflow.Ellipsis
        )
        if (!badge.unlocked) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(50))
                    .background(palette.borderSubtle)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(progress)
                        .clip(RoundedCornerShape(50))
                        .background(accent.copy(alpha = 0.7f))
                )
            }
            Text(
                text = "${badge.current}/${badge.target}",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 9.sp,
                    fontFeatureSettings = TabularNumerals
                ),
                color = palette.textMuted
            )
        } else {
            Text("Unlocked", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = palette.statusGreen)
        }
    }
}

@Composable
private fun MoodTrendLineChart(
    points: List<TrendPoint>,
    accentColor: Color
) {
    val palette = LocalDiaryPalette.current
    val finitePoints = remember(points) { points.filter { it.averageMood.isFinite() } }
    if (finitePoints.isEmpty()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(148.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(palette.glassChipFill)
                .padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = if (palette.isDark) 0.16f else 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ShowChart,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(20.dp)
                )
            }
            Text(
                text = "Log a few days to reveal your mood curve",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary,
                textAlign = TextAlign.Center
            )
        }
        return
    }

    val dateFormatter = remember { DateTimeFormatter.ofPattern("MMM d") }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(155.dp)
                .padding(horizontal = 6.dp, vertical = 8.dp)
        ) {
            val width = size.width
            val height = size.height
            if (width <= 0f || height <= 0f) return@Canvas
            val minY = 1f
            val maxY = 5f

            for (level in 1..5) {
                val y = height - ((level - minY) / (maxY - minY)) * height
                drawLine(color = palette.borderSubtle.copy(alpha = 0.7f), start = Offset(0f, y), end = Offset(width, y), strokeWidth = 1.dp.toPx())
            }

            val coords = finitePoints.mapIndexed { idx, point ->
                val x = if (finitePoints.size == 1) width / 2f else (idx.toFloat() / (finitePoints.size - 1).toFloat()) * width
                val clamped = point.averageMood.coerceIn(minY, maxY)
                val y = height - ((clamped - minY) / (maxY - minY)) * height
                Offset(x, y)
            }

            if (coords.size >= 2) {
                val linePath = Path().apply {
                    moveTo(coords.first().x, coords.first().y)
                    for (i in 0 until coords.size - 1) {
                        val p0 = coords[i]
                        val p1 = coords[i + 1]
                        val controlX = (p0.x + p1.x) / 2f
                        cubicTo(controlX, p0.y, controlX, p1.y, p1.x, p1.y)
                    }
                }
                val fillPath = Path().apply {
                    addPath(linePath)
                    lineTo(coords.last().x, height)
                    lineTo(coords.first().x, height)
                    close()
                }
                drawPath(path = fillPath, brush = Brush.verticalGradient(colors = listOf(accentColor.copy(alpha = 0.34f), Color.Transparent)))
                drawPath(path = linePath, color = accentColor, style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round))
            }

            coords.forEachIndexed { idx, offset ->
                val pointMood = Mood.fromAverage(finitePoints[idx].averageMood.toDouble())
                drawCircle(color = palette.background, radius = 6.dp.toPx(), center = offset)
                drawCircle(color = pointMood.color, radius = 4.5.dp.toPx(), center = offset)
            }
        }

        if (finitePoints.size == 1) {
            Text(finitePoints.first().date.format(dateFormatter), style = MaterialTheme.typography.labelMedium, color = palette.textMuted, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        } else {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(finitePoints.first().date.format(dateFormatter), style = MaterialTheme.typography.labelMedium, color = palette.textMuted)
                Text(finitePoints.last().date.format(dateFormatter), style = MaterialTheme.typography.labelMedium, color = palette.textMuted)
            }
        }
    }
}

@Composable
private fun YearInPixelsGrid(
    year: Int,
    dayAverages: Map<LocalDate, Float>,
    onTapPixel: (LocalDate, Float?) -> Unit
) {
    val hScroll = rememberScrollState()
    val palette = LocalDiaryPalette.current
    val monthLetters = listOf("J", "F", "M", "A", "M", "J", "J", "A", "S", "O", "N", "D")

    Column(
        modifier = Modifier.fillMaxWidth().horizontalScroll(hScroll),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            Spacer(modifier = Modifier.width(22.dp))
            monthLetters.forEach { letter ->
                Text(letter, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = palette.textMuted, textAlign = TextAlign.Center, modifier = Modifier.width(18.dp))
            }
        }
        for (day in 1..31) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = if (day == 1 || day % 5 == 0) day.toString() else "",
                    fontSize = 9.sp,
                    color = palette.textMuted,
                    textAlign = TextAlign.End,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.width(22.dp)
                )
                for (month in 1..12) {
                    val ym = YearMonth.of(year, month)
                    if (day <= ym.lengthOfMonth()) {
                        val date = ym.atDay(day)
                        val avg = dayAverages[date]?.takeIf { it.isFinite() }
                        val pixelColor = avg?.let { Mood.fromAverage(it.toDouble()).color } ?: palette.glassChipFill
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(pixelColor)
                                .clickable { onTapPixel(date, avg) }
                        )
                    } else {
                        Spacer(modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun MonthlyHeatmapGrid(
    month: YearMonth,
    dayAverages: Map<LocalDate, Float>,
    onTapPixel: (LocalDate, Float?) -> Unit
) {
    val palette = LocalDiaryPalette.current
    val label = remember(month) {
        "${month.month.getDisplayName(TextStyle.FULL, Locale.getDefault())} ${month.year}"
    }
    val firstDay = month.atDay(1)
    val leading = firstDay.dayOfWeek.value - 1
    val daysInMonth = month.lengthOfMonth()
    val rows = (leading + daysInMonth + 6) / 7

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
        for (row in 0 until rows) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (col in 0 until 7) {
                    val d = row * 7 + col - leading + 1
                    if (d in 1..daysInMonth) {
                        val date = month.atDay(d)
                        val avg = dayAverages[date]?.takeIf { it.isFinite() }
                        val bg = avg?.let { Mood.fromAverage(it.toDouble()).color } ?: palette.glassChipFill
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(34.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(bg)
                                .clickable { onTapPixel(date, avg) },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(d.toString(), style = MaterialTheme.typography.labelMedium, color = if (avg != null) MoodOnColor else palette.textMuted, maxLines = 1)
                        }
                    } else {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}
