package com.cosmic.dailydiary

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.cosmic.dailydiary.data.PreferencesManager
import com.cosmic.dailydiary.ui.DiaryViewModel
import com.cosmic.dailydiary.ui.screens.CalendarScreen
import com.cosmic.dailydiary.ui.screens.PinLockScreen
import com.cosmic.dailydiary.ui.screens.SettingsScreen
import com.cosmic.dailydiary.ui.screens.StatsScreen
import com.cosmic.dailydiary.ui.screens.TodayScreen
import com.cosmic.dailydiary.ui.theme.AmoledBackground
import com.cosmic.dailydiary.ui.theme.CosmicDiaryTheme
import com.cosmic.dailydiary.ui.theme.LocalAccentColor
import com.cosmic.dailydiary.ui.theme.MoodRadCoral
import com.cosmic.dailydiary.ui.theme.MoodRadGold
import com.cosmic.dailydiary.ui.theme.NavBarSurface
import com.cosmic.dailydiary.ui.theme.TextSecondary
import java.time.LocalDate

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
            val vm: DiaryViewModel = viewModel(factory = DiaryViewModel.factory(dao))
            val composer by vm.composer.collectAsState()
            val accentColor = composer.selectedMood?.color ?: MoodRadGold
            val secondaryAccent = composer.selectedMood?.secondaryColor ?: MoodRadCoral

            CosmicDiaryTheme(
                accentColor = accentColor,
                secondaryAccent = secondaryAccent
            ) {
                var isUnlocked by remember {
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
    val accent = LocalAccentColor.current

    val composer by viewModel.composer.collectAsState()
    val entries by viewModel.entries.collectAsState()
    val activities by viewModel.activities.collectAsState()
    val displayedMonth by viewModel.displayedMonth.collectAsState()
    val selectedDate by viewModel.selectedCalendarDate.collectAsState()
    val stats by viewModel.stats.collectAsState()

    val todayKey = LocalDate.now().toString()
    val todayEntries = remember(entries, todayKey) {
        entries.filter { it.date == todayKey }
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

    Scaffold(
        containerColor = AmoledBackground,
        bottomBar = {
            NavigationBar(containerColor = NavBarSurface) {
                DiaryTab.entries.forEach { tab ->
                    val selected = currentRoute == tab.route
                    NavigationBarItem(
                        selected = selected,
                        onClick = { navigateToTab(tab) },
                        icon = { Icon(imageVector = tab.icon, contentDescription = tab.label) },
                        label = { Text(text = tab.label) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = AmoledBackground,
                            selectedTextColor = accent,
                            indicatorColor = accent,
                            unselectedIconColor = TextSecondary,
                            unselectedTextColor = TextSecondary
                        )
                    )
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = DiaryTab.TODAY.route,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(DiaryTab.TODAY.route) {
                TodayScreen(
                    state = composer,
                    activities = activities,
                    todayEntries = todayEntries,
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
                    onAddActivity = viewModel::addCustomActivity,
                    onDeleteActivity = viewModel::deleteActivity,
                    onExportJson = { viewModel.exportBackupJson() },
                    onImportJson = { json -> viewModel.importBackupJson(json) }
                )
            }
        }
    }
}
