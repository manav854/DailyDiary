package com.cosmic.dailydiary

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.cosmic.dailydiary.data.PreferencesManager
import com.cosmic.dailydiary.ui.DiaryViewModel
import com.cosmic.dailydiary.ui.components.FloatingNavItem
import com.cosmic.dailydiary.ui.components.GlassAmbientBackground
import com.cosmic.dailydiary.ui.components.GlassFloatingNavBar
import com.cosmic.dailydiary.ui.components.rememberCurrentDate
import com.cosmic.dailydiary.ui.screens.CalendarScreen
import com.cosmic.dailydiary.ui.screens.PinLockScreen
import com.cosmic.dailydiary.ui.screens.SettingsScreen
import com.cosmic.dailydiary.ui.screens.StatsScreen
import com.cosmic.dailydiary.ui.screens.TodayScreen
import com.cosmic.dailydiary.ui.theme.CosmicDiaryTheme
import com.cosmic.dailydiary.ui.theme.LocalIsDarkTheme

private enum class DiaryTab(
    val route: String,
    val label: String,
    val icon: ImageVector
) {
    TODAY("today", "Today", Icons.Rounded.EditNote),
    CALENDAR("calendar", "Calendar", Icons.Rounded.CalendarMonth),
    STATS("stats", "Stats", Icons.Rounded.Insights),
    SETTINGS("settings", "Settings", Icons.Rounded.Settings)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as DailyDiaryApp
        val dao = app.database.diaryDao()
        val prefs = app.preferences
        setContent {
            val vm: DiaryViewModel = viewModel(
                factory = DiaryViewModel.factory(dao, prefs, app.applicationContext)
            )
            val composer by vm.composer.collectAsState()
            val themeStyle by vm.themeStyle.collectAsState()
            val themeMode by vm.themeMode.collectAsState()

            CosmicDiaryTheme(
                themeStyle = themeStyle,
                themeMode = themeMode,
                moodAccentColor = composer.selectedMood?.color,
                moodSecondaryColor = composer.selectedMood?.secondaryColor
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

                var isUnlocked by rememberSaveable {
                    mutableStateOf(!(prefs.pinEnabled && prefs.hasPin()))
                }
                if (!isUnlocked) {
                    PinLockScreen(
                        onVerify = { input -> prefs.verifyPin(input) },
                        onUnlocked = { isUnlocked = true }
                    )
                } else {
                    CosmicDiaryRoot(viewModel = vm, preferences = prefs)
                }
            }
        }
    }
}

@Composable
private fun CosmicDiaryRoot(
    viewModel: DiaryViewModel,
    preferences: PreferencesManager
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: DiaryTab.TODAY.route

    val composer by viewModel.composer.collectAsState()
    val entries by viewModel.entries.collectAsState()
    val activities by viewModel.activities.collectAsState()
    val displayedMonth by viewModel.displayedMonth.collectAsState()
    val selectedDate by viewModel.selectedCalendarDate.collectAsState()
    val stats by viewModel.stats.collectAsState()
    val themeStyle by viewModel.themeStyle.collectAsState()
    val themeMode by viewModel.themeMode.collectAsState()
    val backupStatus by viewModel.backupStatus.collectAsState()

    val today = rememberCurrentDate()
    LaunchedEffect(today) {
        viewModel.refreshCurrentDate(today)
    }
    val todayKey = remember(today) { today.toString() }
    val todayEntries = remember(entries, todayKey) {
        entries.filter { it.date == todayKey }
    }

    val density = LocalDensity.current
    val isImeVisible = WindowInsets.ime.getBottom(density) > 0

    val navItems = remember {
        DiaryTab.entries.map { FloatingNavItem(it.route, it.label, it.icon) }
    }

    fun navigateToTab(tab: DiaryTab) {
        if (currentRoute != tab.route) {
            navController.navigate(tab.route) {
                popUpTo(DiaryTab.TODAY.route) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    GlassAmbientBackground {
        Box(modifier = Modifier.fillMaxSize()) {
            NavHost(
                navController = navController,
                startDestination = DiaryTab.TODAY.route,
                modifier = Modifier.fillMaxSize()
            ) {
                composable(DiaryTab.TODAY.route) {
                    TodayScreen(
                        state = composer,
                        activities = activities,
                        todayEntries = todayEntries,
                        currentStreak = stats.currentStreak,
                        themeStyle = themeStyle,
                        backupStatus = backupStatus,
                        bottomContentPadding = if (isImeVisible) 24.dp else 116.dp,
                        onCycleTheme = viewModel::cycleThemeStyle,
                        onOpenStats = { navigateToTab(DiaryTab.STATS) },
                        onOpenBackupSettings = { navigateToTab(DiaryTab.SETTINGS) },
                        onSelectMood = viewModel::selectMood,
                        onToggleActivity = viewModel::toggleActivity,
                        onAddActivity = viewModel::addCustomActivity,
                        onNoteChange = viewModel::updateNote,
                        onShufflePrompt = viewModel::shufflePrompt,
                        onSave = viewModel::saveEntry,
                        onEditEntry = { entry -> viewModel.startEditing(entry) },
                        onDeleteEntry = viewModel::deleteEntry,
                        onCancelEdit = viewModel::cancelEditing
                    )
                }
                composable(DiaryTab.CALENDAR.route) {
                    CalendarScreen(
                        displayedMonth = displayedMonth,
                        selectedDate = selectedDate,
                        entries = entries,
                        activities = activities,
                        onPreviousMonth = viewModel::previousMonth,
                        onNextMonth = viewModel::nextMonth,
                        onSelectDate = viewModel::selectCalendarDate,
                        onEditEntry = { entry ->
                            viewModel.startEditing(entry)
                            navigateToTab(DiaryTab.TODAY)
                        },
                        onDeleteEntry = viewModel::deleteEntry
                    )
                }
                composable(DiaryTab.STATS.route) {
                    StatsScreen(stats = stats)
                }
                composable(DiaryTab.SETTINGS.route) {
                    SettingsScreen(
                        preferences = preferences,
                        activities = activities,
                        themeStyle = themeStyle,
                        themeMode = themeMode,
                        backupStatus = backupStatus,
                        onThemeStyleChange = viewModel::setThemeStyle,
                        onThemeModeChange = viewModel::setThemeMode,
                        onAutoBackupChange = viewModel::setAutoBackupEnabled,
                        onRunBackupNow = viewModel::runManualAutoBackup,
                        onRestoreLocalBackup = { viewModel.restoreFromLocalAutoBackup() },
                        onExternalBackupSaved = viewModel::recordExternalBackupSaved,
                        onAddActivity = viewModel::addCustomActivity,
                        onDeleteActivity = viewModel::deleteActivity,
                        onExportJson = { viewModel.exportBackupJson() },
                        onImportJson = { json -> viewModel.importBackupJson(json) }
                    )
                }
            }

            // Floating Frosted Glass Pill Dock — hidden while keyboard is open to avoid overlapping input
            AnimatedVisibility(
                visible = !isImeVisible,
                enter = fadeIn() + slideInVertically { it / 2 },
                exit = fadeOut() + slideOutVertically { it / 2 },
                modifier = Modifier.align(Alignment.BottomCenter)
            ) {
                GlassFloatingNavBar(
                    items = navItems,
                    selectedRoute = currentRoute,
                    onSelect = { route ->
                        DiaryTab.entries.firstOrNull { it.route == route }?.let(::navigateToTab)
                    }
                )
            }
        }
    }
}
