package com.cosmic.dailydiary.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cosmic.dailydiary.data.Mood
import com.cosmic.dailydiary.ui.StatsUiState
import com.cosmic.dailydiary.ui.TrendPoint
import com.cosmic.dailydiary.ui.theme.AmoledBackground
import com.cosmic.dailydiary.ui.theme.CardElevated
import com.cosmic.dailydiary.ui.theme.CardSurface
import com.cosmic.dailydiary.ui.theme.LocalAccentColor
import com.cosmic.dailydiary.ui.theme.MoodRadCoral
import com.cosmic.dailydiary.ui.theme.MoodRadGold
import com.cosmic.dailydiary.ui.theme.SubtleBorder
import com.cosmic.dailydiary.ui.theme.TextMuted
import com.cosmic.dailydiary.ui.theme.TextPrimary
import com.cosmic.dailydiary.ui.theme.TextSecondary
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
            .background(AmoledBackground)
            .verticalScroll(scrollState)
            .padding(horizontal = 18.dp, vertical = 16.dp),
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
                style = MaterialTheme.typography.displaySmall
            )
        }

        // Top KPI Row: Streak + Average Mood
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Card(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = CardSurface),
                border = BorderStroke(1.dp, MoodRadCoral.copy(alpha = 0.45f))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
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
                            tint = AmoledBackground,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Text(
                        text = "${stats.currentStreak}d",
                        style = MaterialTheme.typography.displaySmall,
                        color = MoodRadCoral
                    )
                    Text(
                        text = "Current Streak",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Best: ${stats.longestStreak} days",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextMuted
                    )
                }
            }

            val avgMoodEnum = if (stats.totalEntries > 0) {
                Mood.fromAverage(stats.averageMood.toDouble())
            } else null
            val avgColor = avgMoodEnum?.color ?: accent

            Card(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = CardSurface),
                border = BorderStroke(1.dp, avgColor.copy(alpha = 0.45f))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(avgColor.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = avgMoodEnum?.icon ?: Icons.Rounded.Star,
                            contentDescription = null,
                            tint = avgColor,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Text(
                        text = if (stats.totalEntries > 0) {
                            String.format(Locale.getDefault(), "%.1f", stats.averageMood)
                        } else "—",
                        style = MaterialTheme.typography.displaySmall,
                        color = avgColor
                    )
                    Text(
                        text = avgMoodEnum?.let { "Avg: ${it.label}" } ?: "Average Mood",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "${stats.totalEntries} entries · ${stats.totalDaysLogged} days",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextMuted
                    )
                }
            }
        }

        // Smooth Mood Trend Line Chart
        Card(
            shape = RoundedCornerShape(26.dp),
            colors = CardDefaults.cardColors(containerColor = CardSurface),
            border = BorderStroke(1.dp, SubtleBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ShowChart,
                            contentDescription = null,
                            tint = accent
                        )
                        Text(
                            text = "Mood Trend",
                            style = MaterialTheme.typography.titleLarge
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(7, 30).forEach { range ->
                            val selected = trendRange == range
                            Surface(
                                color = if (selected) accent else CardElevated,
                                shape = RoundedCornerShape(50),
                                modifier = Modifier.clickable { trendRange = range }
                            ) {
                                Text(
                                    text = "${range}D",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) AmoledBackground else TextSecondary,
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
        }

        // Year in Pixels / Monthly Mood Heatmap
        Card(
            shape = RoundedCornerShape(26.dp),
            colors = CardDefaults.cardColors(containerColor = CardSurface),
            border = BorderStroke(1.dp, SubtleBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GridView,
                            contentDescription = null,
                            tint = accent
                        )
                        Text(
                            text = if (heatmapMode == "YEAR") "Year in Pixels" else "Month Heatmap",
                            style = MaterialTheme.typography.titleLarge
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("YEAR" to "Year", "MONTH" to "Month").forEach { (key, label) ->
                            val selected = heatmapMode == key
                            Surface(
                                color = if (selected) accent else CardElevated,
                                shape = RoundedCornerShape(50),
                                modifier = Modifier.clickable { heatmapMode = key }
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) AmoledBackground else TextSecondary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }

                if (heatmapMode == "YEAR") {
                    YearInPixelsGrid(
                        year = LocalDate.now().year,
                        dayAverages = stats.dayAverages
                    )
                } else {
                    MonthlyHeatmapGrid(
                        month = YearMonth.now(),
                        dayAverages = stats.dayAverages
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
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
                                color = TextMuted
                            )
                        }
                    }
                }
            }
        }

        // Mood Breakdown Animated Bars
        Card(
            shape = RoundedCornerShape(26.dp),
            colors = CardDefaults.cardColors(containerColor = CardSurface),
            border = BorderStroke(1.dp, SubtleBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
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
                        style = MaterialTheme.typography.titleLarge
                    )
                }

                val maxCount = (stats.moodCounts.values.maxOrNull() ?: 1).coerceAtLeast(1)

                Mood.entries.forEach { mood ->
                    val count = stats.moodCounts[mood] ?: 0
                    val targetFraction = if (stats.totalEntries == 0) 0f else count.toFloat() / maxCount.toFloat()
                    val percent = if (stats.totalEntries == 0) 0 else ((count * 100f) / stats.totalEntries).toInt()
                    val animatedFraction by animateFloatAsState(
                        targetValue = targetFraction,
                        animationSpec = tween(durationMillis = 550),
                        label = "bar_${mood.name}"
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = mood.icon,
                            contentDescription = mood.label,
                            tint = mood.color,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = mood.label,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextPrimary,
                            modifier = Modifier.width(46.dp)
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(14.dp)
                                .clip(RoundedCornerShape(50))
                                .background(CardElevated)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(animatedFraction)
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
                            color = TextSecondary,
                            textAlign = TextAlign.End,
                            modifier = Modifier.width(56.dp)
                        )
                    }
                }
            }
        }

        // Top Activities by Mood Insights
        if (availableInsightMoods.isNotEmpty() && activeInsightMood != null) {
            Card(
                shape = RoundedCornerShape(26.dp),
                colors = CardDefaults.cardColors(containerColor = CardSurface),
                border = BorderStroke(1.dp, activeInsightMood.color.copy(alpha = 0.4f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = "Top Activities by Mood",
                        style = MaterialTheme.typography.titleLarge
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        availableInsightMoods.forEach { mood ->
                            val selected = mood == activeInsightMood
                            Surface(
                                color = if (selected) mood.color else CardElevated,
                                shape = RoundedCornerShape(50),
                                modifier = Modifier.clickable { selectedInsightMood = mood }
                            ) {
                                Text(
                                    text = mood.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) AmoledBackground else TextSecondary,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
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
                                .background(CardElevated)
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${insight.activity.emoji}  ${insight.activity.label}",
                                style = MaterialTheme.typography.bodyLarge,
                                color = TextPrimary
                            )
                            Text(
                                text = "${insight.count}×",
                                style = MaterialTheme.typography.titleMedium,
                                color = activeInsightMood.color,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        // Overall Top Activities
        if (stats.topActivities.isNotEmpty()) {
            Card(
                shape = RoundedCornerShape(26.dp),
                colors = CardDefaults.cardColors(containerColor = CardSurface),
                border = BorderStroke(1.dp, SubtleBorder)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Most Logged Activities",
                        style = MaterialTheme.typography.titleLarge
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        stats.topActivities.forEach { insight ->
                            Surface(
                                color = CardElevated,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, SubtleBorder)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "${insight.activity.emoji} ${insight.activity.label}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextPrimary,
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

        Spacer(modifier = Modifier.height(14.dp))
    }
}

@Composable
private fun MoodTrendLineChart(
    points: List<TrendPoint>,
    accentColor: Color
) {
    if (points.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(CardElevated),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Log a few days to reveal your mood curve!",
                style = MaterialTheme.typography.bodyMedium,
                color = TextMuted
            )
        }
        return
    }

    val dateFormatter = DateTimeFormatter.ofPattern("MMM d")

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(155.dp)
                .padding(horizontal = 6.dp, vertical = 8.dp)
        ) {
            val width = size.width
            val height = size.height
            val minY = 1f
            val maxY = 5f

            // Subtle horizontal guide lines for Awful(1) -> Rad(5)
            for (level in 1..5) {
                val y = height - ((level - minY) / (maxY - minY)) * height
                drawLine(
                    color = SubtleBorder.copy(alpha = 0.6f),
                    start = Offset(0f, y),
                    end = Offset(width, y),
                    strokeWidth = 1.dp.toPx()
                )
            }

            val coords = points.mapIndexed { idx, point ->
                val x = if (points.size == 1) {
                    width / 2f
                } else {
                    (idx.toFloat() / (points.size - 1).toFloat()) * width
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
                        colors = listOf(accentColor.copy(alpha = 0.32f), Color.Transparent)
                    )
                )

                drawPath(
                    path = linePath,
                    color = accentColor,
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            coords.forEachIndexed { idx, offset ->
                val pointMood = Mood.fromAverage(points[idx].averageMood.toDouble())
                drawCircle(
                    color = AmoledBackground,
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
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = points.first().date.format(dateFormatter),
                style = MaterialTheme.typography.labelMedium,
                color = TextMuted
            )
            if (points.size > 1) {
                Text(
                    text = points.last().date.format(dateFormatter),
                    style = MaterialTheme.typography.labelMedium,
                    color = TextMuted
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
    val hScroll = rememberScrollState()
    val monthLetters = listOf("J", "F", "M", "A", "M", "J", "J", "A", "S", "O", "N", "D")

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(hScroll),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        // Month header row
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Spacer(modifier = Modifier.width(20.dp))
            monthLetters.forEach { letter ->
                Text(
                    text = letter,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextMuted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.width(18.dp)
                )
            }
        }

        // 31 rows of pixels
        for (day in 1..31) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (day == 1 || day % 5 == 0) day.toString() else "",
                    fontSize = 9.sp,
                    color = TextMuted,
                    textAlign = TextAlign.End,
                    modifier = Modifier.width(20.dp)
                )
                for (month in 1..12) {
                    val ym = YearMonth.of(year, month)
                    if (day <= ym.lengthOfMonth()) {
                        val date = ym.atDay(day)
                        val avg = dayAverages[date]
                        val pixelColor = avg?.let { Mood.fromAverage(it.toDouble()).color } ?: CardElevated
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
    val label = "${month.month.getDisplayName(TextStyle.FULL, Locale.getDefault())} ${month.year}"
    val firstDay = month.atDay(1)
    val leading = firstDay.dayOfWeek.value - 1
    val daysInMonth = month.lengthOfMonth()
    val rows = (leading + daysInMonth + 6) / 7

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary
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
                        val avg = dayAverages[date]
                        val bg = avg?.let { Mood.fromAverage(it.toDouble()).color } ?: CardElevated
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
                                color = if (avg != null) AmoledBackground else TextMuted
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
