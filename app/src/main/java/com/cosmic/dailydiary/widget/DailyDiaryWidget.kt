package com.cosmic.dailydiary.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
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
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.cosmic.dailydiary.MainActivity
import com.cosmic.dailydiary.R
import com.cosmic.dailydiary.data.BackupManager
import com.cosmic.dailydiary.data.DiaryDatabase
import com.cosmic.dailydiary.data.DiaryEntry
import com.cosmic.dailydiary.data.Mood
import com.cosmic.dailydiary.data.PreferencesManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate

object DailyDiaryWidgetContract {
    const val EXTRA_OPEN_TODAY_ENTRY = "extra_open_today_entry"
    val MOOD_LEVEL_KEY = ActionParameters.Key<Int>("mood_level")
}

object DailyDiaryWidgetUpdater {
    suspend fun updateAll(context: Context) {
        runCatching {
            DailyDiaryWidget().updateAll(context.applicationContext)
        }
    }
}

class DailyDiaryWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = DailyDiaryWidget()
}

class QuickMoodLogAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val level = parameters[DailyDiaryWidgetContract.MOOD_LEVEL_KEY] ?: return
        val mood = Mood.fromLevel(level.coerceIn(1, 5))
        val appContext = context.applicationContext

        withContext(Dispatchers.IO) {
            val db = DiaryDatabase.getInstance(appContext)
            val dao = db.diaryDao()
            val prefs = PreferencesManager(appContext)
            val now = System.currentTimeMillis()
            val entry = DiaryEntry(
                date = LocalDate.now().toString(),
                moodLevel = mood.level,
                activitiesCsv = "",
                prompt = "Quick Check-in",
                note = "",
                createdAt = now,
                customMoodKey = mood.name,
                templateId = "",
                tagsCsv = ""
            )
            dao.upsertEntry(entry)
            if (prefs.autoBackupEnabled) {
                runCatching {
                    val allEntries = dao.getAllEntriesIncludingTrashOnce()
                    val activeCount = allEntries.count { !it.isTrashed }
                    BackupManager.saveLocalAutoBackup(
                        context = appContext,
                        entries = allEntries,
                        activities = dao.getAllActivitiesOnce(),
                        timestamp = now,
                        moods = dao.getAllMoodsOnce(),
                        goals = dao.getAllGoalsOnce(),
                        reminders = dao.getAllRemindersOnce()
                    )
                    prefs.lastBackupTimestamp = now
                    prefs.lastBackupEntryCount = activeCount
                }
            }
        }
        DailyDiaryWidgetUpdater.updateAll(appContext)
    }
}

/**
 * Resizable, privacy-safe frosted-glass Bento home screen widget built with Jetpack Glance.
 * Shows only date, streak, today's entry count, latest mood state, and quick mood check-in
 * actions — never private diary text, prompts, tags, or photos.
 */
class DailyDiaryWidget : GlanceAppWidget() {

    companion object {
        private val COMPACT_SIZE = DpSize(180.dp, 80.dp)
        private val MEDIUM_SIZE = DpSize(250.dp, 118.dp)
        private val LARGE_SIZE = DpSize(250.dp, 185.dp)
    }

    override val sizeMode: SizeMode = SizeMode.Responsive(
        setOf(COMPACT_SIZE, MEDIUM_SIZE, LARGE_SIZE)
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val appContext = context.applicationContext
        val state = withContext(Dispatchers.IO) {
            val prefs = PreferencesManager(appContext)
            val entries = runCatching {
                DiaryDatabase.getInstance(appContext).diaryDao().getAllEntriesOnce()
            }.getOrDefault(emptyList())
            val appLockOn = (prefs.pinEnabled && prefs.hasPin()) || prefs.biometricEnabled
            WidgetStateMapper.buildState(
                entries = entries,
                today = LocalDate.now(),
                isAppLockEnabled = appLockOn,
                themeStyle = prefs.themeStyle
            )
        }

        val openEntryIntent = Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(DailyDiaryWidgetContract.EXTRA_OPEN_TODAY_ENTRY, true)
        }

        provideContent {
            GlanceTheme {
                DailyDiaryWidgetContent(state = state, openEntryIntent = openEntryIntent)
            }
        }
    }
}

@Composable
private fun DailyDiaryWidgetContent(
    state: WidgetUiState,
    openEntryIntent: Intent
) {
    val size = LocalSize.current
    val isCompact = size.height < 110.dp
    val isLarge = size.height >= 175.dp

    val isCream = state.themeVariant == WidgetThemeVariant.WARM_CREAM
    val isDynamic = state.themeVariant == WidgetThemeVariant.MATERIAL_YOU

    val rootBg = when (state.themeVariant) {
        WidgetThemeVariant.WARM_CREAM -> GlanceModifier.background(ImageProvider(R.drawable.widget_glass_cream))
        WidgetThemeVariant.AMOLED_DARK -> GlanceModifier.background(ImageProvider(R.drawable.widget_glass_dark))
        WidgetThemeVariant.MATERIAL_YOU -> GlanceModifier.background(GlanceTheme.colors.widgetBackground)
            .cornerRadius(26.dp)
    }
    val tileBg = when (state.themeVariant) {
        WidgetThemeVariant.WARM_CREAM -> GlanceModifier.background(ImageProvider(R.drawable.widget_tile_cream))
        WidgetThemeVariant.AMOLED_DARK -> GlanceModifier.background(ImageProvider(R.drawable.widget_tile_dark))
        WidgetThemeVariant.MATERIAL_YOU -> GlanceModifier.background(GlanceTheme.colors.secondaryContainer)
            .cornerRadius(18.dp)
    }
    val ctaBg = when (state.themeVariant) {
        WidgetThemeVariant.WARM_CREAM -> GlanceModifier.background(ImageProvider(R.drawable.widget_cta_cream))
        WidgetThemeVariant.AMOLED_DARK -> GlanceModifier.background(ImageProvider(R.drawable.widget_cta_dark))
        WidgetThemeVariant.MATERIAL_YOU -> GlanceModifier.background(GlanceTheme.colors.primary)
            .cornerRadius(999.dp)
    }

    val textPrimary: ColorProvider = when {
        isDynamic -> GlanceTheme.colors.onSurface
        isCream -> ColorProvider(Color(0xFF231F20))
        else -> ColorProvider(Color(0xFFFFFFFF))
    }
    val textSecondary: ColorProvider = when {
        isDynamic -> GlanceTheme.colors.onSurfaceVariant
        isCream -> ColorProvider(Color(0xFF5C5552))
        else -> ColorProvider(Color(0xFFB8B8CC))
    }
    val accentText: ColorProvider = when {
        isDynamic -> GlanceTheme.colors.primary
        isCream -> ColorProvider(Color(0xFFB05433))
        else -> ColorProvider(Color(0xFFFFD166))
    }
    val ctaText: ColorProvider = when {
        isDynamic -> GlanceTheme.colors.onPrimary
        isCream -> ColorProvider(Color(0xFFFFFDF8))
        else -> ColorProvider(Color(0xFF121218))
    }

    val latestEmoji = state.latestMoodLevel?.let { lvl ->
        WidgetStateMapper.quickMoodOptions.firstOrNull { it.level == lvl }?.emoji
    } ?: "🪐"
    val moodStatusText = if (state.latestMoodLabel != null) {
        "$latestEmoji ${state.latestMoodLabel}"
    } else {
        "No check-in yet"
    }

    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .then(rootBg)
            .padding(if (isCompact) 12.dp else 14.dp)
    ) {
        when {
            isCompact -> {
                Row(
                    modifier = GlanceModifier
                        .fillMaxSize()
                        .clickable(actionStartActivity(openEntryIntent)),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = GlanceModifier.defaultWeight()) {
                        Text(
                            text = state.displayDate.uppercase(),
                            style = TextStyle(color = accentText, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        )
                        Spacer(modifier = GlanceModifier.height(2.dp))
                        Text(
                            text = moodStatusText,
                            style = TextStyle(color = textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "🔥 ${state.currentStreak}d streak",
                            style = TextStyle(color = textSecondary, fontSize = 11.sp)
                        )
                    }
                    Spacer(modifier = GlanceModifier.width(8.dp))
                    Box(
                        modifier = GlanceModifier
                            .then(ctaBg)
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                            .clickable(actionStartActivity(openEntryIntent)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (state.isAppLockEnabled) "Unlock & Write" else "Write",
                            style = TextStyle(color = ctaText, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        )
                    }
                }
            }

            isLarge -> {
                Column(modifier = GlanceModifier.fillMaxSize()) {
                    Row(
                        modifier = GlanceModifier
                            .fillMaxWidth()
                            .clickable(actionStartActivity(openEntryIntent)),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = GlanceModifier.defaultWeight()) {
                            Text(
                                text = "DAILYDIARY · ${state.displayDate.uppercase()}",
                                style = TextStyle(color = accentText, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = if (state.latestMoodLabel != null) "Today feels ${state.latestMoodLabel}" else "Quick Check-in",
                                style = TextStyle(color = textPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                            )
                        }
                        if (state.isAppLockEnabled) {
                            Box(
                                modifier = GlanceModifier
                                    .then(tileBg)
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = "🔒 Private",
                                    style = TextStyle(color = textSecondary, fontSize = 10.sp, fontWeight = FontWeight.Medium)
                                )
                            }
                        }
                    }

                    Spacer(modifier = GlanceModifier.height(10.dp))

                    // Asymmetric Bento status strip
                    Row(modifier = GlanceModifier.fillMaxWidth()) {
                        Column(
                            modifier = GlanceModifier
                                .defaultWeight()
                                .then(tileBg)
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                                .clickable(actionStartActivity(openEntryIntent))
                        ) {
                            Text(
                                text = "TODAY'S MOOD",
                                style = TextStyle(color = textSecondary, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            )
                            Spacer(modifier = GlanceModifier.height(2.dp))
                            Text(
                                text = moodStatusText,
                                style = TextStyle(color = textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            )
                        }
                        Spacer(modifier = GlanceModifier.width(8.dp))
                        Column(
                            modifier = GlanceModifier
                                .then(tileBg)
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                                .clickable(actionStartActivity(openEntryIntent)),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "STREAK",
                                style = TextStyle(color = textSecondary, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            )
                            Spacer(modifier = GlanceModifier.height(2.dp))
                            Text(
                                text = "🔥 ${state.currentStreak}d",
                                style = TextStyle(color = accentText, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            )
                        }
                    }

                    Spacer(modifier = GlanceModifier.height(10.dp))

                    Text(
                        text = "ONE-TAP MOOD LOG",
                        style = TextStyle(color = textSecondary, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    )
                    Spacer(modifier = GlanceModifier.height(5.dp))

                    Row(modifier = GlanceModifier.fillMaxWidth()) {
                        WidgetStateMapper.quickMoodOptions.forEachIndexed { idx, option ->
                            if (idx > 0) Spacer(modifier = GlanceModifier.width(5.dp))
                            val isSelected = state.latestMoodLevel == option.level
                            val moodTileMod = if (isSelected) {
                                GlanceModifier
                                    .defaultWeight()
                                    .background(ColorProvider(Mood.fromLevel(option.level).color.copy(alpha = 0.42f)))
                                    .cornerRadius(14.dp)
                            } else {
                                GlanceModifier
                                    .defaultWeight()
                                    .then(tileBg)
                            }
                            Column(
                                modifier = moodTileMod
                                    .padding(vertical = 7.dp)
                                    .clickable(
                                        actionRunCallback<QuickMoodLogAction>(
                                            actionParametersOf(DailyDiaryWidgetContract.MOOD_LEVEL_KEY to option.level)
                                        )
                                    ),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(text = option.emoji, style = TextStyle(fontSize = 17.sp))
                                Text(
                                    text = option.label,
                                    style = TextStyle(
                                        color = textPrimary,
                                        fontSize = 9.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                    )
                                )
                            }
                        }
                    }

                    Spacer(modifier = GlanceModifier.defaultWeight())

                    Row(
                        modifier = GlanceModifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = GlanceModifier
                                .defaultWeight()
                                .then(ctaBg)
                                .padding(vertical = 9.dp)
                                .clickable(actionStartActivity(openEntryIntent)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (state.isAppLockEnabled) {
                                    "🔒 Unlock & Write Today's Entry"
                                } else {
                                    "✏️ Open Today's Entry (${state.todayEntryCount})"
                                },
                                style = TextStyle(color = ctaText, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            )
                        }
                    }
                }
            }

            else -> {
                // Medium (default 4×2) Bento layout
                Column(modifier = GlanceModifier.fillMaxSize()) {
                    Row(
                        modifier = GlanceModifier
                            .fillMaxWidth()
                            .clickable(actionStartActivity(openEntryIntent)),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = GlanceModifier.defaultWeight()) {
                            Text(
                                text = state.displayDate.uppercase(),
                                style = TextStyle(color = accentText, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = "$moodStatusText  ·  🔥 ${state.currentStreak}d",
                                style = TextStyle(color = textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            )
                        }
                        Box(
                            modifier = GlanceModifier
                                .then(ctaBg)
                                .padding(horizontal = 11.dp, vertical = 6.dp)
                                .clickable(actionStartActivity(openEntryIntent)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (state.isAppLockEnabled) "🔒 Write" else "✏️ Write",
                                style = TextStyle(color = ctaText, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            )
                        }
                    }

                    Spacer(modifier = GlanceModifier.height(8.dp))

                    Row(modifier = GlanceModifier.fillMaxWidth()) {
                        WidgetStateMapper.quickMoodOptions.forEachIndexed { idx, option ->
                            if (idx > 0) Spacer(modifier = GlanceModifier.width(5.dp))
                            val isSelected = state.latestMoodLevel == option.level
                            val moodTileMod = if (isSelected) {
                                GlanceModifier
                                    .defaultWeight()
                                    .background(ColorProvider(Mood.fromLevel(option.level).color.copy(alpha = 0.42f)))
                                    .cornerRadius(14.dp)
                            } else {
                                GlanceModifier
                                    .defaultWeight()
                                    .then(tileBg)
                            }
                            Column(
                                modifier = moodTileMod
                                    .padding(vertical = 6.dp)
                                    .clickable(
                                        actionRunCallback<QuickMoodLogAction>(
                                            actionParametersOf(DailyDiaryWidgetContract.MOOD_LEVEL_KEY to option.level)
                                        )
                                    ),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(text = option.emoji, style = TextStyle(fontSize = 16.sp))
                                Text(
                                    text = option.label,
                                    style = TextStyle(
                                        color = textPrimary,
                                        fontSize = 9.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
