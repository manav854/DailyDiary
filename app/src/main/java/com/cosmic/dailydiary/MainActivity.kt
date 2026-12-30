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
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.cosmic.dailydiary.ui.DiaryViewModel
import com.cosmic.dailydiary.ui.screens.CalendarScreen
import com.cosmic.dailydiary.ui.screens.StatsScreen
import com.cosmic.dailydiary.ui.screens.TodayScreen
import com.cosmic.dailydiary.ui.theme.CosmicCardElevated
import com.cosmic.dailydiary.ui.theme.CosmicDeepNavy
import com.cosmic.dailydiary.ui.theme.CosmicDiaryTheme
import com.cosmic.dailydiary.ui.theme.CosmicGold
import com.cosmic.dailydiary.ui.theme.CosmicNavBar
import com.cosmic.dailydiary.ui.theme.CosmicTextSecondary

private enum class DiaryTab(
    val route: String,
    val label: String,
    val icon: ImageVector
) {
    TODAY("today", "Today", Icons.Rounded.EditNote),
    CALENDAR("calendar", "Calendar", Icons.Rounded.CalendarMonth),
    STATS("stats", "Stats", Icons.Rounded.Insights)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val dao = (application as DailyDiaryApp).database.diaryDao()
        setContent {
            CosmicDiaryTheme {
                val vm: DiaryViewModel = viewModel(factory = DiaryViewModel.factory(dao))
                CosmicDiaryRoot(viewModel = vm)
            }
        }
    }
}

@Composable
private fun CosmicDiaryRoot(viewModel: DiaryViewModel) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: DiaryTab.TODAY.route

    val todayState by viewModel.todayState.collectAsState()
    val entries by viewModel.entries.collectAsState()
    val displayedMonth by viewModel.displayedMonth.collectAsState()
    val stats by viewModel.stats.collectAsState()

    Scaffold(
        containerColor = CosmicDeepNavy,
        bottomBar = {
            NavigationBar(containerColor = CosmicNavBar) {
                DiaryTab.entries.forEach { tab ->
                    val selected = currentRoute == tab.route
                    NavigationBarItem(
                        selected = selected,
                        onClick = {
                            if (!selected) {
                                navController.navigate(tab.route) {
                                    popUpTo(DiaryTab.TODAY.route) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        },
                        icon = { Icon(imageVector = tab.icon, contentDescription = tab.label) },
                        label = { Text(text = tab.label) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = CosmicDeepNavy,
                            selectedTextColor = CosmicGold,
                            indicatorColor = CosmicGold,
                            unselectedIconColor = CosmicTextSecondary,
                            unselectedTextColor = CosmicTextSecondary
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
                    state = todayState,
                    onSelectMood = viewModel::selectMood,
                    onToggleActivity = viewModel::toggleActivity,
                    onNoteChange = viewModel::updateNote,
                    onSave = viewModel::saveTodayEntry
                )
            }
            composable(DiaryTab.CALENDAR.route) {
                CalendarScreen(
                    displayedMonth = displayedMonth,
                    entries = entries,
                    onPreviousMonth = viewModel::previousMonth,
                    onNextMonth = viewModel::nextMonth,
                    onDeleteEntry = viewModel::deleteEntry
                )
            }
            composable(DiaryTab.STATS.route) {
                StatsScreen(stats = stats)
            }
        }
    }
}
