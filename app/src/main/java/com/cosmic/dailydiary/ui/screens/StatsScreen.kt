package com.cosmic.dailydiary.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cosmic.dailydiary.data.Mood
import com.cosmic.dailydiary.ui.StatsUiState
import com.cosmic.dailydiary.ui.TrendPoint
import com.cosmic.dailydiary.ui.components.GlassCard
import com.cosmic.dailydiary.ui.components.GlassPillSurface
import com.cosmic.dailydiary.ui.components.rememberCurrentDate
import com.cosmic.dailydiary.ui.theme.FlameTextLight
import com.cosmic.dailydiary.ui.theme.LocalAccentColor
import com.cosmic.dailydiary.ui.theme.LocalDiaryPalette
import com.cosmic.dailydiary.ui.theme.MoodOnColor
import com.cosmic.dailydiary.ui.theme.MoodRadCoral
import com.cosmic.dailydiary.ui.theme.MoodRadGold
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
    modifier: Modifier = Modifier
) {
    val accent = LocalAccentColor.current
    val palette = LocalDiaryPalette.current
    val today = rememberCurrentDate()
    val scrollState = rememberScrollState()
    var heatmapMode by remember { mutableStateOf("YEAR") } // YEAR or MONTH
    var trendRange by remember { mutableIntStateOf(30) } // 7 or 30
    var selectedInsightMood by remember { mutableStateOf(Mood.RAD) }

    val availableInsightMoods = remember(stats.topActivitiesByMood) {
        Mood.entries.filter { stats.topActivitiesByMood.containsKey(it) }
    }
    val activeInsightMood = if (selectedInsightMood in availableInsightMoods) {
        selectedInsightMood
    } else {
        availableInsightMoods.firstOrNull()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .statusBarsPadding()
            .padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column {
            Text(
                text = "INSIGHTS",
                style = MaterialTheme.typography.labelMedium,
                color = accent
            )
            Text(
                text = "Cosmic Stats",
                style = MaterialTheme.typography.displaySmall,
                color = palette.textPrimary
            )
        }

        // Asymmetric Bento KPI Row: Featured Streak + Average Mood
        val streakTextColor = if (palette.isDark) MoodRadCoral else FlameTextLight
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            GlassCard(
                modifier = Modifier
                    .weight(1.15f)
                    .fillMaxHeight(),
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
                    Icon(
                        imageVector = Icons.Rounded.LocalFireDepartment,
                        contentDescription = null,
                        tint = MoodOnColor,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Text(
                    text = "${stats.currentStreak}d",
                    style = MaterialTheme.typography.displaySmall,
                    color = streakTextColor
                )
                Text(
                    text = "Current Streak",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textPrimary,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Best: ${stats.longestStreak} days",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textMuted
                )
            }

            val avgMoodEnum = if (stats.totalEntries > 0 && stats.averageMood.isFinite()) {
                Mood.fromAverage(stats.averageMood.toDouble())
            } else null
            val avgTintColor = avgMoodEnum?.color ?: accent
            val avgTextColor = avgMoodEnum?.readableColor(palette.isDark) ?: accent

            GlassCard(
                modifier = Modifier
                    .weight(0.9f)
                    .fillMaxHeight(),
                shape = RoundedCornerShape(24.dp),
                accentTint = avgTintColor,
                contentPadding = 16.dp
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(avgTintColor.copy(alpha = 0.22f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = avgMoodEnum?.icon ?: Icons.Rounded.Star,
                        contentDescription = null,
                        tint = avgTextColor,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Text(
                    text = if (stats.totalEntries > 0 && stats.averageMood.isFinite()) {
                        String.format(Locale.getDefault(), "%.1f", stats.averageMood)
                    } else "—",
                    style = MaterialTheme.typography.displaySmall,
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
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textMuted
                )
            }
        }

        // Smooth Mood Trend Line Chart
        GlassCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ShowChart,
                        contentDescription = null,
                        tint = accent
                    )
                    Text(
                        text = "Mood Trend",
                        style = MaterialTheme.typography.titleLarge,
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(7, 30).forEach { range ->
                        val selected = trendRange == range
                        Surface(
                            color = if (selected) accent else palette.glassChipFill,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.clickable { trendRange = range }
                        ) {
                            Text(
                                text = "${range}D",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) palette.onAccent else palette.textSecondary,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }

            val points = if (trendRange == 7) stats.trend7Days else stats.trend30Days
            MoodTrendLineChart(
                points = points,
                accentColor = accent
            )
        }

        // Year in Pixels / Monthly Mood Heatmap
        GlassCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.GridView,
                        contentDescription = null,
                        tint = accent
                    )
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
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }

            if (heatmapMode == "YEAR") {
                YearInPixelsGrid(
                    year = today.year,
                    dayAverages = stats.dayAverages
                )
            } else {
                MonthlyHeatmapGrid(
                    month = YearMonth.from(today),
                    dayAverages = stats.dayAverages
                )
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Mood.entries.reversed().forEach { mood ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(mood.color)
                        )
                        Text(
                            text = mood.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.textMuted,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }

        // Mood Breakdown Animated Bars
        GlassCard {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoGraph,
                    contentDescription = null,
                    tint = accent
                )
                Text(
                    text = "Mood Breakdown",
                    style = MaterialTheme.typography.titleLarge,
                    color = palette.textPrimary
                )
            }

            val maxCount = (stats.moodCounts.values.maxOrNull() ?: 1).coerceAtLeast(1)

            Mood.entries.forEach { mood ->
                val count = stats.moodCounts[mood] ?: 0
                val targetFraction = if (stats.totalEntries == 0) {
                    0f
                } else {
                    (count.toFloat() / maxCount.toFloat()).coerceIn(0f, 1f)
                }
                val percent = if (stats.totalEntries == 0) {
                    0
                } else {
                    ((count * 100f) / stats.totalEntries).toInt().coerceIn(0, 100)
                }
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
                    Icon(
                        imageVector = mood.icon,
                        contentDescription = mood.label,
                        tint = mood.readableColor(palette.isDark),
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = mood.label,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textPrimary,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.width(48.dp)
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(14.dp)
                            .clip(RoundedCornerShape(50))
                            .background(palette.glassChipFill)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(animatedFraction.coerceIn(0f, 1f))
                                .clip(RoundedCornerShape(50))
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(mood.color, mood.secondaryColor)
                                    )
                                )
                        )
                    }
                    Text(
                        text = "$count ($percent%)",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = palette.textSecondary,
                        textAlign = TextAlign.End,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.width(62.dp)
                    )
                }
            }
        }

        // Top Activities by Mood Insights
        if (availableInsightMoods.isNotEmpty() && activeInsightMood != null) {
            GlassCard(accentTint = activeInsightMood.color) {
                Text(
                    text = "Top Activities by Mood",
                    style = MaterialTheme.typography.titleLarge,
                    color = palette.textPrimary
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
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
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                val moodInsights = stats.topActivitiesByMood[activeInsightMood].orEmpty()
                moodInsights.forEach { insight ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(palette.glassChipFill)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${insight.activity.emoji}  ${insight.activity.label}",
                            style = MaterialTheme.typography.bodyLarge,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp)
                        )
                        Text(
                            text = "${insight.count}×",
                            style = MaterialTheme.typography.titleMedium,
                            color = activeInsightMood.readableColor(palette.isDark),
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }

        // Overall Top Activities
        if (stats.topActivities.isNotEmpty()) {
            GlassCard {
                Text(
                    text = "Most Logged Activities",
                    style = MaterialTheme.typography.titleLarge,
                    color = palette.textPrimary
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    stats.topActivities.forEach { insight ->
                        GlassPillSurface(shape = RoundedCornerShape(14.dp)) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "${insight.activity.emoji} ${insight.activity.label}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.textPrimary,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "${insight.count}×",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = accent
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MoodTrendLineChart(
    points: List<TrendPoint>,
    accentColor: Color
) {
    val palette = LocalDiaryPalette.current
    val validPoints = remember(points) { points.filter { it.averageMood.isFinite() } }
    if (validPoints.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(palette.glassChipFill),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Log a few days to reveal your mood curve!",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 12.dp)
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
                drawLine(
                    color = palette.borderSubtle.copy(alpha = 0.7f),
                    start = Offset(0f, y),
                    end = Offset(width, y),
                    strokeWidth = 1.dp.toPx()
                )
            }

            val coords = validPoints.mapIndexed { idx, point ->
                val x = if (validPoints.size == 1) {
                    width / 2f
                } else {
                    (idx.toFloat() / (validPoints.size - 1).toFloat()) * width
                }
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

                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(accentColor.copy(alpha = 0.34f), Color.Transparent)
                    )
                )

                drawPath(
                    path = linePath,
                    color = accentColor,
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            coords.forEachIndexed { idx, offset ->
                val pointMood = Mood.fromAverage(validPoints[idx].averageMood.toDouble())
                drawCircle(
                    color = palette.surface,
                    radius = 6.dp.toPx(),
                    center = offset
                )
                drawCircle(
                    color = pointMood.color,
                    radius = 4.5.dp.toPx(),
                    center = offset
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = if (validPoints.size == 1) Arrangement.Center else Arrangement.SpaceBetween
        ) {
            Text(
                text = validPoints.first().date.format(dateFormatter),
                style = MaterialTheme.typography.labelMedium,
                color = palette.textMuted
            )
            if (validPoints.size > 1) {
                Text(
                    text = validPoints.last().date.format(dateFormatter),
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textMuted
                )
            }
        }
    }
}

@Composable
private fun YearInPixelsGrid(
    year: Int,
    dayAverages: Map<LocalDate, Float>
) {
    val palette = LocalDiaryPalette.current
    val hScroll = rememberScrollState()
    val monthLetters = listOf("J", "F", "M", "A", "M", "J", "J", "A", "S", "O", "N", "D")

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(hScroll),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Spacer(modifier = Modifier.width(22.dp))
            monthLetters.forEach { letter ->
                Text(
                    text = letter,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.textMuted,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.width(18.dp)
                )
            }
        }

        for (day in 1..31) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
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
    dayAverages: Map<LocalDate, Float>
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
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.textSecondary
        )
        for (row in 0 until rows) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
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
                                .background(bg),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = d.toString(),
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                softWrap = false,
                                color = if (avg != null) MoodOnColor else palette.textMuted
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}
