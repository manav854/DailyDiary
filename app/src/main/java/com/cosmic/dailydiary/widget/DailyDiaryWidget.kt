package com.cosmic.dailydiary.widget

import android.content.Context
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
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
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.cosmic.dailydiary.data.BackupManager
import com.cosmic.dailydiary.data.DiaryDao
import com.cosmic.dailydiary.data.DiaryDatabase
import com.cosmic.dailydiary.data.DiaryEntry
import com.cosmic.dailydiary.data.Mood
import com.cosmic.dailydiary.data.PreferencesManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate

object DailyDiaryWidgetContract {
    const val EXTRA_OPEN_TODAY_ENTRY = "extra_open_today_entry"
    val MOOD_LEVEL_KEY = ActionParameters.Key<Int>("mood_level")
    val MOOD_KEY_PARAM = ActionParameters.Key<String>("mood_key")
}

private fun safeLogWarn(tag: String, message: String, error: Throwable? = null) {
    runCatching {
        if (error != null) Log.w(tag, message, error) else Log.w(tag, message)
    }
}

private fun safeLogError(tag: String, message: String, error: Throwable? = null) {
    runCatching {
        if (error != null) Log.e(tag, message, error) else Log.e(tag, message)
    }
}

object DailyDiaryWidgetUpdater {
    private const val TAG = "DailyDiaryWidgetUpdater"

    suspend fun updateAll(context: Context) {
        val appContext = context.applicationContext
        val widgets: List<GlanceAppWidget> = listOf(
            DailyDiaryWidget(),
            QuickCaptureWidget(),
            StreakMoodWidget(),
            MiniCalendarWidget()
        )
        widgets.forEach { widget ->
            runCatching {
                widget.updateAll(appContext)
            }.onFailure { err ->
                if (err is CancellationException) throw err
                safeLogWarn(TAG, "Failed updating ${widget::class.java.simpleName}", err)
            }
        }
    }
}

/**
 * Pure-dependency helper invoked by [QuickMoodLogAction] (and unit tests) so quick mood logging
 * always resolves active custom moods, updates all widgets immediately after Room insert,
 * and never aborts the widget refresh if optional local auto-backup fails.
 */
internal suspend fun logQuickMood(
    dao: DiaryDao,
    moodKey: String?,
    fallbackLevel: Int?,
    dateKey: String = LocalDate.now().toString(),
    nowMs: Long = System.currentTimeMillis(),
    onWidgetsRefresh: suspend () -> Unit,
    onBackup: suspend (Long) -> Unit = {}
): Result<DiaryEntry> {
    return try {
        val moods = runCatching { dao.getAllMoodsOnce() }.getOrDefault(emptyList())
        val normalizedKey = moodKey?.trim().orEmpty()
        val matchedEntity = if (normalizedKey.isNotEmpty()) {
            moods.firstOrNull { !it.isArchived && it.key.equals(normalizedKey, ignoreCase = true) }
        } else {
            null
        } ?: fallbackLevel?.let { lvl ->
            moods.firstOrNull { !it.isArchived && it.level == lvl.coerceIn(1, 5) }
        }

        val resolvedLevel = matchedEntity?.level?.coerceIn(1, 5)
            ?: fallbackLevel?.coerceIn(1, 5)
            ?: return Result.failure(IllegalArgumentException("Missing mood identifier"))
        val resolvedKey = matchedEntity?.key?.takeIf { it.isNotBlank() }
            ?: normalizedKey.takeIf { it.isNotBlank() }
            ?: Mood.fromLevel(resolvedLevel).name

        val entry = DiaryEntry(
            date = dateKey,
            moodLevel = resolvedLevel,
            activitiesCsv = "",
            prompt = "Quick Check-in",
            note = "",
            createdAt = nowMs,
            customMoodKey = resolvedKey,
            templateId = "",
            tagsCsv = ""
        )
        dao.upsertEntry(entry)
        // Refresh all placed widgets immediately so today's logged mood highlights without delay
        onWidgetsRefresh()
        // Run optional local backup cleanly after the UI refresh
        runCatching { onBackup(nowMs) }.onFailure { err ->
            if (err is CancellationException) throw err
            safeLogWarn("QuickMoodLogAction", "Silent local backup after quick mood failed", err)
        }
        Result.success(entry)
    } catch (ce: CancellationException) {
        throw ce
    } catch (e: Exception) {
        safeLogError("QuickMoodLogAction", "Failed to save quick mood check-in", e)
        Result.failure(e)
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
        val moodKey = parameters[DailyDiaryWidgetContract.MOOD_KEY_PARAM]
        val level = parameters[DailyDiaryWidgetContract.MOOD_LEVEL_KEY]
        if (moodKey.isNullOrBlank() && level == null) {
            safeLogWarn("QuickMoodLogAction", "Ignoring quick mood tap with no mood parameters")
            return
        }
        val appContext = context.applicationContext
        withContext(Dispatchers.IO) {
            val dao = DiaryDatabase.getInstance(appContext).diaryDao()
            val prefs = PreferencesManager(appContext)
            logQuickMood(
                dao = dao,
                moodKey = moodKey,
                fallbackLevel = level,
                onWidgetsRefresh = { DailyDiaryWidgetUpdater.updateAll(appContext) },
                onBackup = { timestamp ->
                    if (prefs.autoBackupEnabled) {
                        val allEntries = dao.getAllEntriesIncludingTrashOnce()
                        val activeCount = allEntries.count { !it.isTrashed }
                        BackupManager.saveLocalAutoBackup(
                            context = appContext,
                            entries = allEntries,
                            activities = dao.getAllActivitiesOnce(),
                            timestamp = timestamp,
                            moods = dao.getAllMoodsOnce(),
                            goals = dao.getAllGoalsOnce(),
                            reminders = dao.getAllRemindersOnce()
                        )
                        prefs.lastBackupTimestamp = timestamp
                        prefs.lastBackupEntryCount = activeCount
                    }
                }
            )
        }
    }
}

/**
 * Widget 1: Quick Mood Bar (4x1 default, resizable up to 4x2).
 * Uses the user's active custom moods/colors for zero-friction background Room logging
 * without requiring App Lock unlock, plus a quick Write button.
 */
class DailyDiaryWidget : GlanceAppWidget() {

    companion object {
        private val COMPACT_BAR_SIZE = DpSize(180.dp, 56.dp)
        private val MEDIUM_SIZE = DpSize(250.dp, 112.dp)
        private val LARGE_SIZE = DpSize(250.dp, 178.dp)
    }

    override val sizeMode: SizeMode = SizeMode.Responsive(
        setOf(COMPACT_BAR_SIZE, MEDIUM_SIZE, LARGE_SIZE)
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val appContext = context.applicationContext
        val state = withContext(Dispatchers.IO) {
            val snapshot = WidgetRuntime.loadSnapshot(appContext)
            WidgetStateMapper.buildState(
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

        val quickWriteIntent = WidgetRuntime.buildLaunchIntent(
            context = appContext,
            action = QuickCaptureMode.WRITE.action
        )
        val openTodayIntent = WidgetRuntime.buildLaunchIntent(
            context = appContext,
            action = WidgetStateMapper.ACTION_OPEN_TODAY,
            openTodayExtra = true
        )

        provideContent {
            GlanceTheme {
                QuickMoodBarContent(
                    state = state,
                    quickWriteIntent = quickWriteIntent,
                    openTodayIntent = openTodayIntent
                )
            }
        }
    }
}

@Composable
private fun QuickMoodBarContent(
    state: WidgetUiState,
    quickWriteIntent: android.content.Intent,
    openTodayIntent: android.content.Intent
) {
    val size = LocalSize.current
    val isBar = size.height < 105.dp
    val isLarge = size.height >= 170.dp
    val colors = rememberWidgetPalette(state.themeVariant)

    val moodStatusText = if (state.latestMoodLabel != null) {
        "${state.latestMoodEmoji ?: "🪐"} ${state.latestMoodLabel}"
    } else {
        "No check-in yet"
    }

    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .then(colors.rootBg)
            .padding(horizontal = 10.dp, vertical = if (isBar) 8.dp else 12.dp)
    ) {
        when {
            isBar -> {
                Row(
                    modifier = GlanceModifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    state.moodOptions.forEachIndexed { idx, option ->
                        if (idx > 0) Spacer(modifier = GlanceModifier.width(4.dp))
                        val isSelected = isMoodOptionSelected(state, option)
                        val moodBg = if (isSelected) {
                            GlanceModifier
                                .defaultWeight()
                                .fillMaxHeight()
                                .background(ColorProvider(Color(option.colorHex).copy(alpha = 0.45f)))
                                .cornerRadius(14.dp)
                        } else {
                            GlanceModifier
                                .defaultWeight()
                                .fillMaxHeight()
                                .then(colors.tileBg)
                        }
                        Box(
                            modifier = moodBg
                                .clickable(
                                    actionRunCallback<QuickMoodLogAction>(
                                        actionParametersOf(
                                            DailyDiaryWidgetContract.MOOD_KEY_PARAM to option.key,
                                            DailyDiaryWidgetContract.MOOD_LEVEL_KEY to option.level
                                        )
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = option.emoji,
                                style = TextStyle(fontSize = 18.sp)
                            )
                        }
                    }
                    Spacer(modifier = GlanceModifier.width(5.dp))
                    Box(
                        modifier = GlanceModifier
                            .width(42.dp)
                            .fillMaxHeight()
                            .then(colors.ctaBg)
                            .clickable(actionStartActivity(quickWriteIntent)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "✏️",
                            style = TextStyle(color = colors.ctaText, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        )
                    }
                }
            }

            isLarge -> {
                Column(modifier = GlanceModifier.fillMaxSize()) {
                    Row(
                        modifier = GlanceModifier
                            .fillMaxWidth()
                            .clickable(actionStartActivity(openTodayIntent)),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = GlanceModifier.defaultWeight()) {
                            Text(
                                text = "DAILYDIARY · ${state.displayDate.uppercase()}",
                                style = TextStyle(color = colors.accentText, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = if (state.latestMoodLabel != null) "Today feels ${state.latestMoodLabel}" else "Quick Check-in",
                                style = TextStyle(color = colors.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                            )
                        }
                        if (state.isAppLockEnabled) {
                            Box(
                                modifier = GlanceModifier
                                    .then(colors.tileBg)
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = "🔒 Private",
                                    style = TextStyle(color = colors.textSecondary, fontSize = 10.sp, fontWeight = FontWeight.Medium)
                                )
                            }
                        }
                    }

                    Spacer(modifier = GlanceModifier.height(9.dp))

                    Row(modifier = GlanceModifier.fillMaxWidth()) {
                        Column(
                            modifier = GlanceModifier
                                .defaultWeight()
                                .then(colors.tileBg)
                                .clickable(actionStartActivity(openTodayIntent))
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = "TODAY'S MOOD",
                                style = TextStyle(color = colors.textSecondary, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = moodStatusText,
                                style = TextStyle(color = colors.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            )
                        }
                        Spacer(modifier = GlanceModifier.width(8.dp))
                        Column(
                            modifier = GlanceModifier
                                .then(colors.tileBg)
                                .clickable(actionStartActivity(openTodayIntent))
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "STREAK",
                                style = TextStyle(color = colors.textSecondary, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = "🔥 ${state.currentStreak}d",
                                style = TextStyle(color = colors.accentText, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            )
                        }
                    }

                    Spacer(modifier = GlanceModifier.height(9.dp))
                    QuickMoodOptionsRow(state = state, colors = colors, emojiSize = 17, verticalPadding = 7)
                    Spacer(modifier = GlanceModifier.defaultWeight())

                    Box(
                        modifier = GlanceModifier
                            .fillMaxWidth()
                            .then(colors.ctaBg)
                            .clickable(actionStartActivity(quickWriteIntent))
                            .padding(vertical = 9.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (state.isAppLockEnabled) {
                                "✏️ Quick Write (Private)"
                            } else {
                                "✏️ Quick Write (${state.todayEntryCount} today)"
                            },
                            style = TextStyle(color = colors.ctaText, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        )
                    }
                }
            }

            else -> {
                Column(modifier = GlanceModifier.fillMaxSize()) {
                    Row(
                        modifier = GlanceModifier
                            .fillMaxWidth()
                            .clickable(actionStartActivity(openTodayIntent)),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = GlanceModifier.defaultWeight()) {
                            Text(
                                text = state.displayDate.uppercase(),
                                style = TextStyle(color = colors.accentText, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = "$moodStatusText  ·  🔥 ${state.currentStreak}d",
                                style = TextStyle(color = colors.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            )
                        }
                        Box(
                            modifier = GlanceModifier
                                .then(colors.ctaBg)
                                .clickable(actionStartActivity(quickWriteIntent))
                                .padding(horizontal = 11.dp, vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "✏️ Write",
                                style = TextStyle(color = colors.ctaText, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            )
                        }
                    }

                    Spacer(modifier = GlanceModifier.height(8.dp))
                    QuickMoodOptionsRow(state = state, colors = colors, emojiSize = 16, verticalPadding = 6)
                }
            }
        }
    }
}

@Composable
private fun QuickMoodOptionsRow(
    state: WidgetUiState,
    colors: WidgetPalette,
    emojiSize: Int,
    verticalPadding: Int
) {
    Row(modifier = GlanceModifier.fillMaxWidth()) {
        state.moodOptions.forEachIndexed { idx, option ->
            if (idx > 0) Spacer(modifier = GlanceModifier.width(5.dp))
            val isSelected = isMoodOptionSelected(state, option)
            val moodTileMod = if (isSelected) {
                GlanceModifier
                    .defaultWeight()
                    .background(ColorProvider(Color(option.colorHex).copy(alpha = 0.42f)))
                    .cornerRadius(14.dp)
            } else {
                GlanceModifier
                    .defaultWeight()
                    .then(colors.tileBg)
            }
            Column(
                modifier = moodTileMod
                    .clickable(
                        actionRunCallback<QuickMoodLogAction>(
                            actionParametersOf(
                                DailyDiaryWidgetContract.MOOD_KEY_PARAM to option.key,
                                DailyDiaryWidgetContract.MOOD_LEVEL_KEY to option.level
                            )
                        )
                    )
                    .padding(vertical = verticalPadding.dp, horizontal = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(text = option.emoji, style = TextStyle(fontSize = emojiSize.sp))
                Text(
                    text = option.label.take(8),
                    style = TextStyle(
                        color = colors.textPrimary,
                        fontSize = 9.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                    ),
                    maxLines = 1
                )
            }
        }
    }
}

private fun isMoodOptionSelected(state: WidgetUiState, option: WidgetMoodOption): Boolean =
    if (!state.latestMoodKey.isNullOrBlank()) {
        state.latestMoodKey.equals(option.key, ignoreCase = true)
    } else {
        state.latestMoodLevel == option.level
    }
