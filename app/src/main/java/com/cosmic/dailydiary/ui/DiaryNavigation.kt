package com.cosmic.dailydiary.ui

/**
 * Top-level destinations displayed in the floating bottom navigation bar.
 */
enum class DiaryTab(
    val route: String,
    val label: String
) {
    TODAY("today", "Today"),
    CALENDAR("calendar", "Entries"),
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
 * Pure-JVM navigation rules ensuring tapping "Today" from any tab (or parameterized route)
 * always pops directly back to the base Today destination instead of fighting restoreState.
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
     * [TabNavigationAction.PopToToday] so Navigation Compose never stalls on saved state.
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
}
