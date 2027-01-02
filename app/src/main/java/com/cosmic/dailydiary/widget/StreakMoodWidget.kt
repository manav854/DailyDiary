package com.cosmic.dailydiary.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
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
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate

class StreakMoodWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = StreakMoodWidget()
}

/**
 * Widget 3: Streak & 7-Day Mood Strip (4x1).
 * Privacy-safe: displays only the current writing streak and Mon–Sun color-coded mood dots.
 * Tapping opens the full app (requiring PIN/Biometric unlock when App Lock is enabled).
 */
class StreakMoodWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val appContext = context.applicationContext
        val state = withContext(Dispatchers.IO) {
            val snapshot = WidgetRuntime.loadSnapshot(appContext)
            WidgetStateMapper.buildStreakStripState(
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
        val openStatsIntent = WidgetRuntime.buildLaunchIntent(
            context = appContext,
            action = WidgetStateMapper.ACTION_OPEN_STATS
        )

        provideContent {
            GlanceTheme {
                StreakMoodStripContent(state = state, openStatsIntent = openStatsIntent)
            }
        }
    }
}

@Composable
private fun StreakMoodStripContent(
    state: WidgetStreakStripState,
    openStatsIntent: android.content.Intent
) {
    val colors = rememberWidgetPalette(state.themeVariant)

    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .then(colors.rootBg)
            .clickable(actionStartActivity(openStatsIntent))
            .padding(horizontal = 12.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = GlanceModifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = GlanceModifier
                    .then(colors.tileBg)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "🔥 ${state.currentStreak}",
                    style = TextStyle(
                        color = colors.accentText,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1
                )
                Text(
                    text = if (state.currentStreak == 1) "day" else "days",
                    style = TextStyle(color = colors.textSecondary, fontSize = 9.sp),
                    maxLines = 1
                )
            }

            Spacer(modifier = GlanceModifier.width(10.dp))

            Row(
                modifier = GlanceModifier.defaultWeight(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                state.days.forEachIndexed { idx, day ->
                    if (idx > 0) Spacer(modifier = GlanceModifier.width(2.dp))
                    val dotColor = when {
                        day.moodColorHex != null -> ColorProvider(Color(day.moodColorHex))
                        day.isFuture -> colors.futureDotColor
                        else -> colors.emptyDotColor
                    }
                    Column(
                        modifier = GlanceModifier.defaultWeight(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = GlanceModifier
                                .size(if (day.isToday) 18.dp else 15.dp)
                                .background(dotColor)
                                .cornerRadius(999.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (day.isToday && day.moodColorHex == null) {
                                Box(
                                    modifier = GlanceModifier
                                        .size(6.dp)
                                        .background(colors.accentText)
                                        .cornerRadius(999.dp)
                                ) {}
                            }
                        }
                        Spacer(modifier = GlanceModifier.height(3.dp))
                        Text(
                            text = day.dayLabel,
                            style = TextStyle(
                                color = if (day.isToday) colors.accentText else colors.textSecondary,
                                fontSize = 9.sp,
                                fontWeight = if (day.isToday) FontWeight.Bold else FontWeight.Medium
                            ),
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}
