package com.cosmic.dailydiary.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class DiaryNavigationTest {

    @Test
    fun resolveTabNavigation_fromEveryOtherTabBackToToday_popsToToday() {
        val otherTabs = listOf(
            DiaryTab.CALENDAR,
            DiaryTab.GOALS,
            DiaryTab.STATS,
            DiaryTab.SETTINGS
        )
        otherTabs.forEach { tab ->
            assertEquals(
                "Expected tapping Today from ${tab.route} to pop directly to Today",
                TabNavigationAction.PopToToday,
                DiaryNavLogic.resolveTabNavigation(tab.route, DiaryTab.TODAY)
            )
        }
        assertEquals(
            TabNavigationAction.PopToToday,
            DiaryNavLogic.resolveTabNavigation(DiaryNavLogic.TRASH_ROUTE, DiaryTab.TODAY)
        )
    }

    @Test
    fun resolveTabNavigation_handlesParameterizedRoutesAndActiveTabResolution() {
        assertEquals("today", DiaryNavLogic.baseRoute("today?date=2026-12-25"))
        assertEquals("calendar", DiaryNavLogic.baseRoute("calendar?month=2026-12#top"))
        assertEquals(DiaryTab.TODAY, DiaryNavLogic.resolveActiveTab("today?date=2026-12-25"))
        assertEquals(DiaryTab.CALENDAR, DiaryNavLogic.resolveActiveTab("calendar"))
        assertEquals(DiaryTab.GOALS, DiaryNavLogic.resolveActiveTab("goals"))
        assertEquals(DiaryTab.STATS, DiaryNavLogic.resolveActiveTab("stats"))
        assertEquals(DiaryTab.SETTINGS, DiaryNavLogic.resolveActiveTab("settings"))
        assertEquals(DiaryTab.SETTINGS, DiaryNavLogic.resolveActiveTab(DiaryNavLogic.TRASH_ROUTE))

        // Parameterized Today route tapping Today pops back cleanly to base Today
        assertEquals(
            TabNavigationAction.PopToToday,
            DiaryNavLogic.resolveTabNavigation("today?date=2026-12-25", DiaryTab.TODAY)
        )
        // Base Today tapping Today is a NoOp
        assertEquals(
            TabNavigationAction.NoOp,
            DiaryNavLogic.resolveTabNavigation(DiaryTab.TODAY.route, DiaryTab.TODAY)
        )
        // Navigating to non-Today tabs uses NavigateToTab
        assertEquals(
            TabNavigationAction.NavigateToTab(DiaryTab.CALENDAR.route),
            DiaryNavLogic.resolveTabNavigation(DiaryTab.TODAY.route, DiaryTab.CALENDAR)
        )
        assertEquals(
            TabNavigationAction.NoOp,
            DiaryNavLogic.resolveTabNavigation(DiaryTab.SETTINGS.route, DiaryTab.SETTINGS)
        )
    }
}
