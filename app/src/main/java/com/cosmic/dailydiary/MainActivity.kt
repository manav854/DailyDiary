package com.cosmic.dailydiary

import android.content.Intent
import android.graphics.Color as AndroidColor
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.cosmic.dailydiary.data.ChangelogFormatter
import com.cosmic.dailydiary.data.ExportDateRange
import com.cosmic.dailydiary.data.PreferencesManager
import com.cosmic.dailydiary.data.UpdateCheckResult
import com.cosmic.dailydiary.data.UpdateChecker
import com.cosmic.dailydiary.data.UpdateInfo
import com.cosmic.dailydiary.data.WidgetThemeMode
import com.cosmic.dailydiary.security.BiometricHelper
import com.cosmic.dailydiary.ui.DiaryNavLogic
import com.cosmic.dailydiary.ui.DiaryTab
import com.cosmic.dailydiary.ui.DiaryViewModel
import com.cosmic.dailydiary.ui.components.FloatingNavItem
import com.cosmic.dailydiary.ui.components.GlassAmbientBackground
import com.cosmic.dailydiary.ui.components.GlassFloatingNavBar
import com.cosmic.dailydiary.ui.components.UpdateAvailableDialog
import com.cosmic.dailydiary.ui.components.WhatsNewDialog
import com.cosmic.dailydiary.ui.components.rememberCurrentDate
import com.cosmic.dailydiary.ui.feedback.FeedbackEvent
import com.cosmic.dailydiary.ui.feedback.FeedbackManager
import com.cosmic.dailydiary.ui.feedback.LocalFeedbackManager
import com.cosmic.dailydiary.ui.screens.CalendarScreen
import com.cosmic.dailydiary.ui.screens.GoalsScreen
import com.cosmic.dailydiary.ui.screens.PinLockScreen
import com.cosmic.dailydiary.ui.screens.QuickCaptureScreen
import com.cosmic.dailydiary.ui.screens.SettingsScreen
import com.cosmic.dailydiary.ui.screens.StatsScreen
import com.cosmic.dailydiary.ui.screens.TodayScreen
import com.cosmic.dailydiary.ui.screens.TrashScreen
import com.cosmic.dailydiary.ui.theme.CosmicDiaryTheme
import com.cosmic.dailydiary.ui.theme.LocalIsDarkTheme
import com.cosmic.dailydiary.widget.DailyDiaryWidgetContract
import com.cosmic.dailydiary.widget.QuickCaptureMode
import com.cosmic.dailydiary.widget.WidgetLaunchDestination
import com.cosmic.dailydiary.widget.WidgetStateMapper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private fun DiaryTab.icon(): ImageVector = when (this) {
    DiaryTab.TODAY -> Icons.Rounded.EditNote
    DiaryTab.CALENDAR -> Icons.Rounded.CalendarMonth
    DiaryTab.GOALS -> Icons.Rounded.Flag
    DiaryTab.STATS -> Icons.Rounded.Insights
    DiaryTab.SETTINGS -> Icons.Rounded.Settings
}

class MainActivity : FragmentActivity() {
    private var pendingTabTrigger by mutableIntStateOf(0)
    private var pendingTargetTab by mutableStateOf<DiaryTab?>(null)
    private var activeQuickCaptureMode by mutableStateOf<QuickCaptureMode?>(null)
    private var quickCaptureNonce by mutableIntStateOf(0)

    private fun handleLaunchIntent(intent: Intent?, prefs: PreferencesManager) {
        if (intent == null) return
        val hasPin = prefs.pinEnabled && prefs.hasPin()
        val isLocked = hasPin || prefs.biometricEnabled
        val destination = WidgetStateMapper.resolveWidgetLaunch(
            action = intent.action,
            hasOpenTodayExtra = intent.getBooleanExtra(DailyDiaryWidgetContract.EXTRA_OPEN_TODAY_ENTRY, false),
            isAppLocked = isLocked
        )
        when (destination) {
            is WidgetLaunchDestination.QuickCapture -> {
                activeQuickCaptureMode = destination.mode
                quickCaptureNonce++
            }
            is WidgetLaunchDestination.OpenFullApp -> {
                activeQuickCaptureMode = null
                val tab = destination.targetTab
                if (tab != null) {
                    pendingTargetTab = tab
                    pendingTabTrigger++
                }
            }
        }
        // Clear consumed action/extra so rotation does not re-trigger capture or tab jumps
        intent.action = null
        intent.removeExtra(DailyDiaryWidgetContract.EXTRA_OPEN_TODAY_ENTRY)
    }

    private fun applyScreenPrivacy(enabled: Boolean) {
        if (enabled) {
            window.setFlags(
                WindowManager.LayoutParams.FLAG_SECURE,
                WindowManager.LayoutParams.FLAG_SECURE
            )
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as DailyDiaryApp
        val prefs = app.preferences
        // Apply FLAG_SECURE immediately before first frame so Recent Apps never leaks content
        applyScreenPrivacy(prefs.screenPrivacyEnabled)
        handleLaunchIntent(intent, prefs)
        enableEdgeToEdge()
        setContent {
            val vm: DiaryViewModel = viewModel(
                factory = DiaryViewModel.factory(app.database, prefs, app.applicationContext)
            )
            val composer by vm.composer.collectAsState()
            val moods by vm.moods.collectAsState()
            val themeStyle by vm.themeStyle.collectAsState()
            val themeMode by vm.themeMode.collectAsState()
            val widgetThemeMode by vm.widgetThemeMode.collectAsState()
            val biometricEnabled by vm.biometricEnabled.collectAsState()
            val screenPrivacyEnabled by vm.screenPrivacyEnabled.collectAsState()
            val hapticsEnabled by vm.hapticsEnabled.collectAsState()
            val soundEffectsEnabled by vm.soundEffectsEnabled.collectAsState()

            val feedbackManager = remember(app.applicationContext) {
                FeedbackManager(
                    context = app.applicationContext,
                    initialHapticsEnabled = prefs.hapticsEnabled,
                    initialSoundEffectsEnabled = prefs.soundEffectsEnabled
                )
            }
            LaunchedEffect(hapticsEnabled, soundEffectsEnabled) {
                feedbackManager.updatePreferences(hapticsEnabled, soundEffectsEnabled)
            }
            DisposableEffect(feedbackManager) {
                onDispose { feedbackManager.release() }
            }

            LaunchedEffect(screenPrivacyEnabled) {
                applyScreenPrivacy(screenPrivacyEnabled)
            }

            val selectedMoodEntity = remember(composer.selectedMoodKey, moods) {
                moods.firstOrNull { it.key == composer.selectedMoodKey }
            }
            val captureModeActive = activeQuickCaptureMode != null
            val moodAccent = if (captureModeActive) null else {
                selectedMoodEntity?.let { Color(it.colorHex) } ?: composer.selectedMood?.color
            }
            val moodSecondary = if (captureModeActive) null else {
                selectedMoodEntity?.let { Color(it.secondaryColorHex) } ?: composer.selectedMood?.secondaryColor
            }

            CompositionLocalProvider(LocalFeedbackManager provides feedbackManager) {
                CosmicDiaryTheme(
                    themeStyle = themeStyle,
                    themeMode = themeMode,
                    moodAccentColor = moodAccent,
                    moodSecondaryColor = moodSecondary
                ) {
                    val isDark = LocalIsDarkTheme.current
                    LaunchedEffect(isDark) {
                        val barStyle = if (isDark) {
                            SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                        } else {
                            SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                        }
                        enableEdgeToEdge(statusBarStyle = barStyle, navigationBarStyle = barStyle)
                    }

                    // Delete old cached update APKs on startup
                    LaunchedEffect(Unit) {
                        withContext(Dispatchers.IO) {
                            UpdateChecker.cleanupOldUpdates(applicationContext)
                        }
                    }

                    // Silent once-per-launch update check (never crashes or shows error toast if offline)
                    var hasAutoCheckedUpdate by rememberSaveable { mutableStateOf(false) }
                    var availableUpdate by remember { mutableStateOf<UpdateInfo?>(null) }
                    LaunchedEffect(Unit) {
                        if (!hasAutoCheckedUpdate && activeQuickCaptureMode == null) {
                            hasAutoCheckedUpdate = true
                            val result = runCatching { UpdateChecker.checkForUpdates() }.getOrNull()
                            if (result is UpdateCheckResult.UpdateAvailable) {
                                availableUpdate = result.info
                            }
                        }
                    }

                    // Post-update "What's New" detection (never shown on fresh install or over lock screen)
                    var showWhatsNew by rememberSaveable { mutableStateOf(false) }
                    LaunchedEffect(Unit) {
                        val currentCode = BuildConfig.VERSION_CODE
                        val lastSeen = prefs.lastSeenVersionCode
                        val hasExisting = prefs.hasExistingInstallState()
                        if (PreferencesManager.shouldShowWhatsNewOnLaunch(currentCode, lastSeen, hasExisting)) {
                            showWhatsNew = true
                        } else if (lastSeen == 0 && !hasExisting) {
                            prefs.lastSeenVersionCode = currentCode
                        }
                    }

                    val hasPin = prefs.pinEnabled && prefs.hasPin()
                    val useBiometric = biometricEnabled && BiometricHelper.canAuthenticate(this@MainActivity)
                    val isLockConfigured = hasPin || useBiometric
                    var isUnlocked by rememberSaveable {
                        mutableStateOf(!isLockConfigured)
                    }

                    val captureMode = activeQuickCaptureMode
                    if (captureMode != null) {
                        // Isolated blank Write-Only composer: never reads entries/composer/timeline
                        QuickCaptureScreen(
                            mode = captureMode,
                            launchNonce = quickCaptureNonce,
                            isLockedWriteOnly = !isUnlocked && isLockConfigured,
                            moods = moods,
                            onSave = { draft -> vm.saveQuickCaptureEntry(draft) },
                            onOpenFullApp = {
                                // Drops out of Write-Only mode -> shows PinLockScreen if locked
                                activeQuickCaptureMode = null
                            },
                            onClose = {
                                activeQuickCaptureMode = null
                                finish()
                            }
                        )
                    } else if (!isUnlocked) {
                        PinLockScreen(
                            hasPin = hasPin,
                            biometricEnabled = useBiometric,
                            onTriggerBiometric = if (useBiometric) {
                                {
                                    BiometricHelper.showPrompt(
                                        activity = this@MainActivity,
                                        negativeButtonText = if (hasPin) "Use PIN" else "Cancel",
                                        onSuccess = {
                                            feedbackManager.play(FeedbackEvent.SAVE_CHIME, window.decorView)
                                            isUnlocked = true
                                        },
                                        onError = { /* User stays on lock screen to retry or enter PIN */ },
                                        onAuthFailed = {
                                            feedbackManager.play(FeedbackEvent.ERROR, window.decorView)
                                        }
                                    )
                                }
                            } else null,
                            onVerify = { input -> prefs.verifyPin(input) },
                            onUnlocked = { isUnlocked = true }
                        )
                    } else {
                        CosmicDiaryRoot(
                            viewModel = vm,
                            preferences = prefs,
                            widgetThemeMode = widgetThemeMode,
                            pendingTab = pendingTargetTab,
                            pendingTabTrigger = pendingTabTrigger
                        )
                        val activeUpdate = availableUpdate
                        if (activeUpdate != null) {
                            UpdateAvailableDialog(
                                info = activeUpdate,
                                onDismiss = { availableUpdate = null }
                            )
                        } else if (showWhatsNew) {
                            WhatsNewDialog(
                                versionName = BuildConfig.VERSION_NAME,
                                rawNotes = ChangelogFormatter.CURRENT_VERSION_NOTES,
                                onDismiss = {
                                    prefs.lastSeenVersionCode = BuildConfig.VERSION_CODE
                                    showWhatsNew = false
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleLaunchIntent(intent, (application as DailyDiaryApp).preferences)
    }
}

@Composable
private fun CosmicDiaryRoot(
    viewModel: DiaryViewModel,
    preferences: PreferencesManager,
    widgetThemeMode: WidgetThemeMode,
    pendingTab: DiaryTab? = null,
    pendingTabTrigger: Int = 0
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: DiaryTab.TODAY.route

    val composer by viewModel.composer.collectAsState()
    val entries by viewModel.entries.collectAsState()
    val trashedEntries by viewModel.trashedEntries.collectAsState()
    val moods by viewModel.moods.collectAsState()
    val activities by viewModel.activities.collectAsState()
    val goalProgressList by viewModel.goalProgressList.collectAsState()
    val reminders by viewModel.reminders.collectAsState()
    val onThisDayMemories by viewModel.onThisDayMemories.collectAsState()
    val availableTags by viewModel.availableTags.collectAsState()
    val smartReminderEnabled by viewModel.smartReminderEnabled.collectAsState()
    val smartReminderHour by viewModel.smartReminderHour.collectAsState()
    val smartReminderMinute by viewModel.smartReminderMinute.collectAsState()
    val displayedMonth by viewModel.displayedMonth.collectAsState()
    val selectedDate by viewModel.selectedCalendarDate.collectAsState()
    val stats by viewModel.stats.collectAsState()
    val themeStyle by viewModel.themeStyle.collectAsState()
    val themeMode by viewModel.themeMode.collectAsState()
    val biometricEnabled by viewModel.biometricEnabled.collectAsState()
    val screenPrivacyEnabled by viewModel.screenPrivacyEnabled.collectAsState()
    val hapticsEnabled by viewModel.hapticsEnabled.collectAsState()
    val soundEffectsEnabled by viewModel.soundEffectsEnabled.collectAsState()
    val backupStatus by viewModel.backupStatus.collectAsState()

    val activeTab = DiaryNavLogic.resolveActiveTab(currentRoute)

    val today = rememberCurrentDate()
    LaunchedEffect(today) {
        viewModel.refreshCurrentDate(today)
    }

    val navItems = remember {
        DiaryTab.entries.map { FloatingNavItem(it.route, it.label, it.icon()) }
    }

    LaunchedEffect(pendingTabTrigger, pendingTab) {
        if (pendingTabTrigger > 0 && pendingTab != null) {
            DiaryNavLogic.performTabNavigation(navController, pendingTab)
        }
    }

    val todayKey = today.toString()
    val todayEntries = remember(entries, todayKey) {
        entries.filter { it.date == todayKey }
    }

    val density = LocalDensity.current
    val isImeVisible = WindowInsets.ime.getBottom(density) > 0
    val navBarBottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val bottomContentPadding = if (isImeVisible) 24.dp else navBarBottomPadding + 116.dp

    GlassAmbientBackground {
        Box(modifier = Modifier.fillMaxSize()) {
            NavHost(
                navController = navController,
                startDestination = DiaryTab.TODAY.route,
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(0f)
            ) {
                composable(DiaryTab.TODAY.route) {
                    TodayScreen(
                        state = composer,
                        moods = moods,
                        activities = activities,
                        todayEntries = todayEntries,
                        onThisDayMemories = onThisDayMemories,
                        availableTags = availableTags,
                        currentStreak = stats.currentStreak,
                        themeStyle = themeStyle,
                        backupStatus = backupStatus,
                        onCycleTheme = viewModel::cycleThemeStyle,
                        onOpenStats = { DiaryNavLogic.performTabNavigation(navController, DiaryTab.STATS) },
                        onOpenBackupSettings = { DiaryNavLogic.performTabNavigation(navController, DiaryTab.SETTINGS) },
                        onSelectMoodEntity = viewModel::selectMoodEntity,
                        onToggleActivity = viewModel::toggleActivity,
                        onAddActivity = viewModel::addCustomActivity,
                        onAddTag = viewModel::addTag,
                        onRemoveTag = viewModel::removeTag,
                        onToggleTag = viewModel::toggleTag,
                        onApplyTemplate = viewModel::applyTemplate,
                        onNoteChange = viewModel::updateNote,
                        onAppendDictation = viewModel::appendDictatedText,
                        onAddPhoto = viewModel::addPhoto,
                        onAddPhotos = viewModel::addPhotos,
                        onRemovePhoto = viewModel::removePhoto,
                        onSetAudioMemo = viewModel::setAudioMemo,
                        onRemoveAudioMemo = viewModel::removeAudioMemo,
                        onShufflePrompt = viewModel::shufflePrompt,
                        onSave = viewModel::saveEntry,
                        onEditEntry = { entry -> viewModel.startEditing(entry) },
                        onDeleteEntry = viewModel::deleteEntry,
                        onCancelEdit = viewModel::cancelEditing,
                        bottomContentPadding = bottomContentPadding
                    )
                }
                composable(DiaryTab.CALENDAR.route) {
                    CalendarScreen(
                        displayedMonth = displayedMonth,
                        selectedDate = selectedDate,
                        entries = entries,
                        activities = activities,
                        moods = moods,
                        availableTags = availableTags,
                        onPreviousMonth = viewModel::previousMonth,
                        onNextMonth = viewModel::nextMonth,
                        onSelectDate = viewModel::selectCalendarDate,
                        onJumpToToday = viewModel::jumpToToday,
                        onWriteForDate = { date ->
                            viewModel.startNewEntryForDate(date)
                            DiaryNavLogic.performTabNavigation(navController, DiaryTab.TODAY)
                        },
                        onEditEntry = { entry ->
                            viewModel.startEditing(entry)
                            DiaryNavLogic.performTabNavigation(navController, DiaryTab.TODAY)
                        },
                        onDeleteEntry = viewModel::deleteEntry,
                        bottomContentPadding = bottomContentPadding
                    )
                }
                composable(DiaryTab.GOALS.route) {
                    GoalsScreen(
                        goalProgressList = goalProgressList,
                        activities = activities,
                        onAddGoal = viewModel::addGoal,
                        onUpdateGoal = viewModel::updateGoal,
                        onSetArchived = viewModel::setGoalArchived,
                        onDeleteGoal = viewModel::deleteGoal,
                        onQuickLog = viewModel::quickLogGoal,
                        bottomContentPadding = bottomContentPadding
                    )
                }
                composable(DiaryTab.STATS.route) {
                    StatsScreen(
                        stats = stats,
                        onStartWriting = { DiaryNavLogic.performTabNavigation(navController, DiaryTab.TODAY) },
                        bottomContentPadding = bottomContentPadding
                    )
                }
                composable(DiaryTab.SETTINGS.route) {
                    SettingsScreen(
                        preferences = preferences,
                        entries = entries,
                        moods = moods,
                        activities = activities,
                        reminders = reminders,
                        smartReminderEnabled = smartReminderEnabled,
                        smartReminderHour = smartReminderHour,
                        smartReminderMinute = smartReminderMinute,
                        themeStyle = themeStyle,
                        themeMode = themeMode,
                        widgetThemeMode = widgetThemeMode,
                        biometricEnabled = biometricEnabled,
                        screenPrivacyEnabled = screenPrivacyEnabled,
                        hapticsEnabled = hapticsEnabled,
                        soundEffectsEnabled = soundEffectsEnabled,
                        trashedCount = trashedEntries.size,
                        backupStatus = backupStatus,
                        onThemeStyleChange = viewModel::setThemeStyle,
                        onThemeModeChange = viewModel::setThemeMode,
                        onWidgetThemeModeChange = viewModel::setWidgetThemeMode,
                        onBiometricChange = viewModel::setBiometricEnabled,
                        onScreenPrivacyChange = viewModel::setScreenPrivacyEnabled,
                        onHapticsChange = viewModel::setHapticsEnabled,
                        onSoundEffectsChange = viewModel::setSoundEffectsEnabled,
                        onResetGeneralSettings = viewModel::resetGeneralSettings,
                        onOpenTrash = { navController.navigate(DiaryNavLogic.TRASH_ROUTE) },
                        onRefreshWidget = viewModel::refreshWidget,
                        onSmartReminderEnabledChange = viewModel::setSmartReminderEnabled,
                        onSmartReminderTimeChange = viewModel::setSmartReminderTime,
                        onAutoBackupChange = viewModel::setAutoBackupEnabled,
                        onRunBackupNow = viewModel::runManualAutoBackup,
                        onRestoreLocalBackup = { viewModel.restoreFromLocalAutoBackup() },
                        onExternalBackupSaved = viewModel::recordExternalBackupSaved,
                        onSaveMood = viewModel::saveMood,
                        onSetMoodArchived = viewModel::setMoodArchived,
                        onDeleteMood = viewModel::deleteMood,
                        onResetMood = viewModel::resetMoodToDefault,
                        onResetAllDefaultMoods = viewModel::resetAllDefaultMoods,
                        onAddActivity = viewModel::addCustomActivity,
                        onUpdateActivity = viewModel::updateActivity,
                        onSetActivityArchived = viewModel::setActivityArchived,
                        onDeleteActivity = viewModel::deleteActivity,
                        onAddReminder = viewModel::addReminder,
                        onUpdateReminder = viewModel::updateReminder,
                        onToggleReminder = viewModel::toggleReminder,
                        onDeleteReminder = viewModel::deleteReminder,
                        onExportJson = { viewModel.exportBackupJson() },
                        onWriteBackupZip = { stream, passphrase -> viewModel.writeBackupZip(stream, passphrase) },
                        onCreateBackupZipShareUri = { passphrase -> viewModel.createShareableBackupZipUri(passphrase) },
                        onImportJson = { json -> viewModel.importBackupJson(json) },
                        onImportBackupStream = { stream, passphrase -> viewModel.importBackupFromStream(stream, passphrase) },
                        onStageExternalImport = { stream, fileName, source -> viewModel.stageExternalImport(stream, fileName, source) },
                        onCommitExternalImport = { staged, skipDupes, onProgress -> viewModel.commitExternalImport(staged, skipDupes, onProgress) },
                        onExportCsv = { viewModel.exportCsv() },
                        onExportMarkdown = { range: ExportDateRange -> viewModel.exportMarkdown(range) },
                        onWritePdf = { stream, range: ExportDateRange -> viewModel.writePdfReport(stream, range) },
                        bottomContentPadding = bottomContentPadding
                    )
                }
                composable(DiaryNavLogic.TRASH_ROUTE) {
                    TrashScreen(
                        trashedEntries = trashedEntries,
                        moods = moods,
                        onBack = { navController.popBackStack() },
                        onRestore = viewModel::restoreFromTrash,
                        onDeletePermanently = viewModel::deleteEntryPermanently,
                        onEmptyTrash = viewModel::emptyTrash,
                        bottomContentPadding = navBarBottomPadding + 28.dp
                    )
                }
            }

            // Subtle non-interactive gradient scrim so scrolling cards glide smoothly under the floating dock
            AnimatedVisibility(
                visible = !isImeVisible && DiaryNavLogic.baseRoute(currentRoute) != DiaryNavLogic.TRASH_ROUTE,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .zIndex(5f)
            ) {
                val scrimBase = MaterialTheme.colorScheme.background
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(navBarBottomPadding + 104.dp)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    scrimBase.copy(alpha = 0.45f),
                                    scrimBase.copy(alpha = 0.88f)
                                )
                            )
                        )
                )
            }

            AnimatedVisibility(
                visible = !isImeVisible && DiaryNavLogic.baseRoute(currentRoute) != DiaryNavLogic.TRASH_ROUTE,
                enter = fadeIn() + slideInVertically { it / 2 },
                exit = fadeOut() + slideOutVertically { it / 2 },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .zIndex(10f)
            ) {
                GlassFloatingNavBar(
                    items = navItems,
                    selectedRoute = activeTab.route,
                    onSelect = { route ->
                        DiaryTab.entries.firstOrNull { it.route == route }?.let { tab ->
                            DiaryNavLogic.performTabNavigation(navController, tab)
                        }
                    }
                )
            }
        }
    }
}
