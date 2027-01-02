package com.cosmic.dailydiary.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.cosmic.dailydiary.data.Mood
import com.cosmic.dailydiary.ui.screens.resolveCalendarDayCellStyle
import com.cosmic.dailydiary.ui.theme.AmoledCardBase
import com.cosmic.dailydiary.ui.theme.AmoledElevated
import com.cosmic.dailydiary.ui.theme.CreamElevated
import com.cosmic.dailydiary.ui.theme.CreamEspresso
import com.cosmic.dailydiary.ui.theme.CreamSurface
import com.cosmic.dailydiary.ui.theme.CreamTerracotta
import com.cosmic.dailydiary.ui.theme.TextPrimary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.max
import kotlin.math.min

class CalendarCellColorsTest {

    private data class ThemeFixture(
        val name: String,
        val isDark: Boolean,
        val cardSurface: Color,
        val primary: Color,
        val surfaceVariant: Color,
        val onSurface: Color,
        val outlineVariant: Color
    )

    private val fixtures = buildList {
        add(
            ThemeFixture(
                name = "Warm Cream Minimal (Light)",
                isDark = false,
                cardSurface = CreamSurface,
                primary = CreamTerracotta,
                surfaceVariant = CreamElevated,
                onSurface = CreamEspresso,
                outlineVariant = Color(0xFFCAC4D0)
            )
        )
        Mood.entries.forEach { mood ->
            add(
                ThemeFixture(
                    name = "Deep AMOLED Dark (${mood.label})",
                    isDark = true,
                    cardSurface = AmoledCardBase,
                    primary = mood.color,
                    surfaceVariant = AmoledElevated,
                    onSurface = TextPrimary,
                    outlineVariant = Color(0xFF49454F)
                )
            )
        }
        add(
            ThemeFixture(
                name = "Material You (Dark)",
                isDark = true,
                cardSurface = Color(0xFF1D1B20),
                primary = Color(0xFFD0BCFF),
                surfaceVariant = Color(0xFF2B2930),
                onSurface = Color(0xFFE6E0E9),
                outlineVariant = Color(0xFF49454F)
            )
        )
        add(
            ThemeFixture(
                name = "Material You (Light)",
                isDark = false,
                cardSurface = Color(0xFFFFFFFF),
                primary = Color(0xFF6750A4),
                surfaceVariant = Color(0xFFE7E0EC),
                onSurface = Color(0xFF1D1B20),
                outlineVariant = Color(0xFFCAC4D0)
            )
        )
    }

    @Test
    fun allThemes_selectedTodayWithEntriesAndEmptyCells_maintainWcagAaContrast() {
        fixtures.forEach { theme ->
            val states = listOf(
                Triple("selected", Triple(true, false, false), false),
                Triple("selected+today+entries", Triple(true, true, true), false),
                Triple("today+empty", Triple(false, true, false), false),
                Triple("unselected+entries", Triple(false, false, true), false),
                Triple("empty", Triple(false, false, false), false)
            )
            states.forEach { (label, flags, isFuture) ->
                val (isSelected, isToday, hasEntries) = flags
                val style = resolveCalendarDayCellStyle(
                    isDark = theme.isDark,
                    primary = theme.primary,
                    surfaceVariant = theme.surfaceVariant,
                    onSurface = theme.onSurface,
                    outlineVariant = theme.outlineVariant,
                    isSelected = isSelected,
                    isToday = isToday,
                    hasEntries = hasEntries,
                    isFuture = isFuture
                )
                val compositedBg = style.backgroundColor.compositeOver(theme.cardSurface)
                val compositedFg = style.textColor.compositeOver(compositedBg)
                val contrast = contrastRatio(compositedFg, compositedBg)
                assertTrue(
                    "Low contrast (${"%.2f".format(contrast)}:1) for ${theme.name} / $label",
                    contrast >= 4.5
                )
                // Ensure no cell ever turns opaque white in dark mode or opaque black in light mode
                assertTrue(
                    "Cell background alpha too opaque (${style.backgroundColor.alpha}) for ${theme.name} / $label",
                    style.backgroundColor.alpha <= 0.40f
                )
            }
        }
    }

    @Test
    fun futureDays_areBorderlessAndMoreMutedThanEmptyDays() {
        fixtures.forEach { theme ->
            val emptyStyle = resolveCalendarDayCellStyle(
                isDark = theme.isDark,
                primary = theme.primary,
                surfaceVariant = theme.surfaceVariant,
                onSurface = theme.onSurface,
                outlineVariant = theme.outlineVariant,
                isSelected = false,
                isToday = false,
                hasEntries = false,
                isFuture = false
            )
            val futureStyle = resolveCalendarDayCellStyle(
                isDark = theme.isDark,
                primary = theme.primary,
                surfaceVariant = theme.surfaceVariant,
                onSurface = theme.onSurface,
                outlineVariant = theme.outlineVariant,
                isSelected = false,
                isToday = false,
                hasEntries = false,
                isFuture = true
            )
            assertEquals(0.dp, futureStyle.borderWidth)
            assertEquals(Color.Transparent, futureStyle.borderColor)
            assertTrue(
                "Expected future fill alpha < empty fill alpha for ${theme.name}",
                futureStyle.backgroundColor.alpha < emptyStyle.backgroundColor.alpha
            )
            assertTrue(
                "Expected future text alpha < empty text alpha for ${theme.name}",
                futureStyle.textColor.alpha < emptyStyle.textColor.alpha
            )
            assertEquals(FontWeight.Normal, futureStyle.fontWeight)
        }
    }

    @Test
    fun selectedAndEntryDays_haveExpectedHierarchyAndBorders() {
        val dark = fixtures.first { it.name.startsWith("Deep AMOLED Dark") }
        val selected = resolveCalendarDayCellStyle(
            isDark = true,
            primary = dark.primary,
            surfaceVariant = dark.surfaceVariant,
            onSurface = dark.onSurface,
            outlineVariant = dark.outlineVariant,
            isSelected = true,
            isToday = false,
            hasEntries = true,
            isFuture = false
        )
        val todayUnselected = resolveCalendarDayCellStyle(
            isDark = true,
            primary = dark.primary,
            surfaceVariant = dark.surfaceVariant,
            onSurface = dark.onSurface,
            outlineVariant = dark.outlineVariant,
            isSelected = false,
            isToday = true,
            hasEntries = false,
            isFuture = false
        )
        val withEntry = resolveCalendarDayCellStyle(
            isDark = true,
            primary = dark.primary,
            surfaceVariant = dark.surfaceVariant,
            onSurface = dark.onSurface,
            outlineVariant = dark.outlineVariant,
            isSelected = false,
            isToday = false,
            hasEntries = true,
            isFuture = false
        )
        assertEquals(1.5.dp, selected.borderWidth)
        assertEquals(dark.primary, selected.borderColor)
        assertEquals(FontWeight.Bold, selected.fontWeight)

        assertEquals(1.25.dp, todayUnselected.borderWidth)
        assertEquals(FontWeight.Bold, todayUnselected.fontWeight)

        assertEquals(0.75.dp, withEntry.borderWidth)
        assertEquals(FontWeight.Bold, withEntry.fontWeight)
        assertEquals(dark.onSurface, withEntry.textColor)
        assertTrue(selected.backgroundColor.alpha > withEntry.backgroundColor.alpha)
    }

    private fun contrastRatio(a: Color, b: Color): Double {
        val l1 = a.luminance().toDouble()
        val l2 = b.luminance().toDouble()
        return (max(l1, l2) + 0.05) / (min(l1, l2) + 0.05)
    }
}
