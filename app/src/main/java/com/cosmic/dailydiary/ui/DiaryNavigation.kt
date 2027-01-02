package com.cosmic.dailydiary.ui

import androidx.navigation.NavController
import androidx.navigation.NavGraph.Companion.findStartDestination

/**
 * Top-level destinations displayed in the floating bottom navigation bar.
 * All 5 routes are clean, static, and argument-free.
 */
enum class DiaryTab(
    val route: String,
    val label: String
) {
    TODAY("today", "Today"),
    CALENDAR("entries", "Entries"),
    GOALS("goals", "Goals"),
    STATS("stats", "Stats"),
    SETTINGS("settings", "Settings")
}

sealed class TabNavigationAction {
    data object NoOp : TabNavigationAction()
    data object PopToToday : TabNavigationAction()
    data class NavigateToTab(val route: String) : TabNavigationAction()
}

/**
 * Deterministic navigation rules for flat top-level tabs.
 * Avoids `saveState`/`restoreState` deadlocks and reads live [NavController] state at tap time.
 */
object DiaryNavLogic {
    const val TRASH_ROUTE = "trash"

    /** Strips query/fragment suffixes (e.g. `"today?date=2026-12-25"` -> `"today"`). */
    fun baseRoute(route: String?): String =
        route?.substringBefore('?')?.substringBefore('#')?.trim().orEmpty()

    /** Resolves which floating nav pill should be highlighted for [route]. */
    fun resolveActiveTab(route: String?): DiaryTab {
        val base = baseRoute(route)
        return if (base == TRASH_ROUTE) {
            DiaryTab.SETTINGS
        } else {
            DiaryTab.entries.firstOrNull { it.route == base } ?: DiaryTab.TODAY
        }
    }

    /**
     * Computes the navigation action when moving from [currentRoute] to [targetTab].
     * Navigating to [DiaryTab.TODAY] from any other tab or parameterized route uses
     * [TabNavigationAction.PopToToday] so Navigation Compose always returns directly to Today.
     */
    fun resolveTabNavigation(currentRoute: String?, targetTab: DiaryTab): TabNavigationAction {
        val currentBase = baseRoute(currentRoute)
        val hasParams = currentRoute?.contains('?') == true
        if (currentBase == targetTab.route && !hasParams) {
            return TabNavigationAction.NoOp
        }
        return if (targetTab == DiaryTab.TODAY) {
            TabNavigationAction.PopToToday
        } else {
            TabNavigationAction.NavigateToTab(targetTab.route)
        }
    }

    /**
     * Executes deterministic bottom-bar navigation against the live [navController] destination
     * with no `saveState`/`restoreState` deadlock risk and no Compose-captured route strings.
     */
    fun performTabNavigation(navController: NavController, tab: DiaryTab) {
        val liveRoute = navController.currentDestination?.route
        when (val action = resolveTabNavigation(liveRoute, tab)) {
            TabNavigationAction.NoOp -> Unit
            TabNavigationAction.PopToToday -> {
                val poppedByRoute = navController.popBackStack(
                    route = DiaryTab.TODAY.route,
                    inclusive = false,
                    saveState = false
                )
                val popped = if (poppedByRoute) {
                    true
                } else {
                    val startDestId = runCatching {
                        navController.graph.findStartDestination().id
                    }.getOrNull()
                    if (startDestId != null) {
                        navController.popBackStack(
                            destinationId = startDestId,
                            inclusive = false,
                            saveState = false
                        )
                    } else {
                        false
                    }
                }
                if (!popped && baseRoute(navController.currentDestination?.route) != DiaryTab.TODAY.route) {
                    navController.navigate(DiaryTab.TODAY.route) {
                        popUpTo(navController.graph.findStartDestination().id) {
                            inclusive = false
                            saveState = false
                        }
                        launchSingleTop = true
                        restoreState = false
                    }
                }
            }
            is TabNavigationAction.NavigateToTab -> {
                navController.navigate(action.route) {
                    popUpTo(navController.graph.findStartDestination().id) {
                        inclusive = false
                        saveState = false
                    }
                    launchSingleTop = true
                    restoreState = false
                }
            }
        }
    }
}
