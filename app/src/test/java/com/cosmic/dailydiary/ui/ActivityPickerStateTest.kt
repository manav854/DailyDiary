package com.cosmic.dailydiary.ui

import com.cosmic.dailydiary.data.ActivityCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ActivityPickerStateTest {

    @Test
    fun defaults_startWithSectionAndEveryCategoryCollapsed() {
        val state = ActivityPickerExpansionState()

        assertFalse(state.isSectionExpanded)
        assertTrue(state.expandedCategories.isEmpty())
        ActivityCategory.entries.forEach { category ->
            assertFalse(
                "Expected ${category.name} to start collapsed",
                state.isCategoryExpanded(category)
            )
        }
    }

    @Test
    fun toggleSection_andCategories_independentlyUpdatesAndPreservesOtherGroups() {
        var state = ActivityPickerExpansionState()

        // Expand main section: categories stay collapsed until tapped
        state = state.toggleSection()
        assertTrue(state.isSectionExpanded)
        ActivityCategory.entries.forEach { category ->
            assertFalse(state.isCategoryExpanded(category))
        }

        // Expand two categories independently
        state = state.toggleCategory(ActivityCategory.HEALTH)
        state = state.toggleCategory(ActivityCategory.WORK)
        assertTrue(state.isCategoryExpanded(ActivityCategory.HEALTH))
        assertTrue(state.isCategoryExpanded(ActivityCategory.WORK))
        assertFalse(state.isCategoryExpanded(ActivityCategory.SOCIAL))

        // Collapsing one category leaves the other expanded
        state = state.toggleCategory(ActivityCategory.HEALTH)
        assertFalse(state.isCategoryExpanded(ActivityCategory.HEALTH))
        assertTrue(state.isCategoryExpanded(ActivityCategory.WORK))

        // Collapsing main section preserves group selection until reset
        state = state.toggleSection()
        assertFalse(state.isSectionExpanded)
        assertTrue(state.isCategoryExpanded(ActivityCategory.WORK))

        // Resetting when switching entries collapses both main section and all groups
        val reset = state.resetCollapsed()
        assertFalse(reset.isSectionExpanded)
        assertEquals(emptySet<ActivityCategory>(), reset.expandedCategories)
    }
}
