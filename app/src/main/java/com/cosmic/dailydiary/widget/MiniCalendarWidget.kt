package com.cosmic.dailydiary.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate

class MiniCalendarWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = MiniCalendarWidget()
}

/**
 * Widget 4: Month Mini-Calendar (2x2 default, resizable to 4x2).
 * Privacy-safe: renders only the current month grid with color-coded mood dots.
 * Tapping opens the Entries tab (requiring PIN/Biometric unlock when App Lock is enabled).
 */
class MiniCalendarWidget : GlanceAppWidget() {

    companion object {
        private val COMPACT_2X2 = DpSize(140.dp, 130.dp)
        private val WIDE_4X2 = DpSize(250.dp, 130.dp)
    }

    override val sizeMode: SizeMode = SizeMode.Responsive(
        setOf(COMPACT_2X2, WIDE_4X2)
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val appContext = context.applicationContext
        val state = withContext(Dispatchers.IO) {
            val snapshot = WidgetRuntime.loadSnapshot(appContext)
            WidgetStateMapper.buildMiniCalendarState(
                entries = snapshot.entries,
                today = LocalDate.now(),
                isAppLockEnabled = snapshot.isAppLockEnabled,
                themeStyle = snapshot.prefs.themeStyle,
                moods = snapshot.moods,
                widgetThemeMode = snapshot.prefs.widgetThemeMode,
                appThemeMode = snapshot.prefs.themeMode,
                isSystemDark = snapshot.isSystemDark,
                sdkInt = snapshot.sdkInt
            )
        }
        val openEntriesIntent = WidgetRuntime.buildLaunchIntent(
            context = appContext,
            action = WidgetStateMapper.ACTION_OPEN_ENTRIES
        )

        provideContent {
            GlanceTheme {
                MiniCalendarContent(state = state, openEntriesIntent = openEntriesIntent)
            }
        }
    }
}

@Composable
private fun MiniCalendarContent(
    state: WidgetMiniCalendarState,
    openEntriesIntent: android.content.Intent
) {
    val size = LocalSize.current
    val isWide = size.width >= 220.dp
    val colors = rememberWidgetPalette(state.themeVariant)
    val rows = state.cells.chunked(7)
    val weekdayLabels = listOf("M", "T", "W", "T", "F", "S", "S")

    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .then(colors.rootBg)
            .clickable(actionStartActivity(openEntriesIntent))
            .padding(horizontal = if (isWide) 14.dp else 10.dp, vertical = 10.dp)
    ) {
        Column(modifier = GlanceModifier.fillMaxSize()) {
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isWide) state.monthLabel else state.monthLabel.substringBefore(' '),
                    style = TextStyle(
                        color = colors.textPrimary,
                        fontSize = if (isWide) 13.sp else 11.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1,
                    modifier = GlanceModifier.defaultWeight()
                )
                Text(
                    text = if (isWide) "${state.entryDaysThisMonth} logged · 🔥 ${state.currentStreak}d" else "${state.entryDaysThisMonth}",
                    style = TextStyle(
                        color = colors.accentText,
                        fontSize = if (isWide) 10.sp else 10.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1
                )
            }

            Spacer(modifier = GlanceModifier.height(4.dp))

            Row(modifier = GlanceModifier.fillMaxWidth()) {
                weekdayLabels.forEach { label ->
                    Box(
                        modifier = GlanceModifier.defaultWeight(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = TextStyle(
                                color = colors.textSecondary,
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1
                        )
                    }
                }
            }

            Spacer(modifier = GlanceModifier.height(2.dp))

            Column(modifier = GlanceModifier.defaultWeight().fillMaxWidth()) {
                rows.forEach { week ->
                    Row(
                        modifier = GlanceModifier.defaultWeight().fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        week.forEach { cell ->
                            Box(
                                modifier = GlanceModifier.defaultWeight(),
                                contentAlignment = Alignment.Center
                            ) {
                                if (cell.dayNumber != null) {
                                    val cellColor = when {
                                        cell.moodColorHex != null -> ColorProvider(Color(cell.moodColorHex))
                                        cell.isToday -> colors.accentText
                                        cell.isFuture -> colors.futureDotColor
                                        else -> colors.emptyDotColor
                                    }
                                    val dotSize = if (isWide) 16.dp else 12.dp
                                    Box(
                                        modifier = GlanceModifier
                                            .size(dotSize)
                                            .background(cellColor)
                                            .cornerRadius(999.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (isWide) {
                                            Text(
                                                text = cell.dayNumber.toString(),
                                                style = TextStyle(
                                                    color = if (cell.moodColorHex != null || cell.isToday) {
                                                        ColorProvider(Color(0xFF121218))
                                                    } else {
                                                        colors.textPrimary
                                                    },
                                                    fontSize = 8.sp,
                                                    fontWeight = if (cell.hasEntry || cell.isToday) FontWeight.Bold else FontWeight.Normal
                                                ),
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
