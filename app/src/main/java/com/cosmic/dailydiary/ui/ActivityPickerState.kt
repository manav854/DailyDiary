package com.cosmic.dailydiary.ui

import com.cosmic.dailydiary.data.ActivityCategory

/**
 * Pure state holder for the expand/collapse state of the "What filled your day?"
 * activities section and its individual category groups in the entry editor.
 * Both the main section and every group default to collapsed.
 */
data class ActivityPickerExpansionState(
    val isSectionExpanded: Boolean = false,
    val expandedCategories: Set<ActivityCategory> = emptySet()
) {
    fun isCategoryExpanded(category: ActivityCategory): Boolean =
        category in expandedCategories

    fun toggleSection(): ActivityPickerExpansionState =
        copy(isSectionExpanded = !isSectionExpanded)

    fun toggleCategory(category: ActivityCategory): ActivityPickerExpansionState =
        copy(
            expandedCategories = if (category in expandedCategories) {
                expandedCategories - category
            } else {
                expandedCategories + category
            }
        )

    fun resetCollapsed(): ActivityPickerExpansionState =
        ActivityPickerExpansionState()
}
