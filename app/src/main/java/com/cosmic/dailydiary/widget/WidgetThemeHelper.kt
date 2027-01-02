package com.cosmic.dailydiary.widget

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.ImageProvider
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.unit.ColorProvider
import com.cosmic.dailydiary.MainActivity
import com.cosmic.dailydiary.R
import com.cosmic.dailydiary.data.DiaryDatabase
import com.cosmic.dailydiary.data.DiaryEntry
import com.cosmic.dailydiary.data.MoodEntity
import com.cosmic.dailydiary.data.PreferencesManager

internal data class WidgetPalette(
    val rootBg: GlanceModifier,
    val tileBg: GlanceModifier,
    val ctaBg: GlanceModifier,
    val textPrimary: ColorProvider,
    val textSecondary: ColorProvider,
    val accentText: ColorProvider,
    val ctaText: ColorProvider,
    val emptyDotColor: ColorProvider,
    val futureDotColor: ColorProvider,
    val isDark: Boolean
)

internal data class WidgetDataSnapshot(
    val entries: List<DiaryEntry>,
    val moods: List<MoodEntity>,
    val prefs: PreferencesManager,
    val isAppLockEnabled: Boolean,
    val isSystemDark: Boolean,
    val sdkInt: Int
)

internal object WidgetRuntime {
    fun isSystemDark(context: Context): Boolean {
        val uiMode = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        return uiMode == Configuration.UI_MODE_NIGHT_YES
    }

    suspend fun loadSnapshot(context: Context): WidgetDataSnapshot {
        val appContext = context.applicationContext
        val prefs = PreferencesManager(appContext)
        val dao = DiaryDatabase.getInstance(appContext).diaryDao()
        val entries = runCatching { dao.getAllEntriesOnce() }.getOrDefault(emptyList())
        val moods = runCatching { dao.getAllMoodsOnce() }.getOrDefault(emptyList())
        val appLockOn = (prefs.pinEnabled && prefs.hasPin()) || prefs.biometricEnabled
        return WidgetDataSnapshot(
            entries = entries,
            moods = moods,
            prefs = prefs,
            isAppLockEnabled = appLockOn,
            isSystemDark = isSystemDark(appContext),
            sdkInt = Build.VERSION.SDK_INT
        )
    }

    fun buildLaunchIntent(
        context: Context,
        action: String,
        openTodayExtra: Boolean = false
    ): Intent = Intent(context.applicationContext, MainActivity::class.java).apply {
        this.action = action
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or
            Intent.FLAG_ACTIVITY_CLEAR_TOP or
            Intent.FLAG_ACTIVITY_SINGLE_TOP
        if (openTodayExtra) {
            putExtra(DailyDiaryWidgetContract.EXTRA_OPEN_TODAY_ENTRY, true)
        }
    }
}

@Composable
internal fun rememberWidgetPalette(variant: WidgetThemeVariant): WidgetPalette {
    val isCream = variant == WidgetThemeVariant.WARM_CREAM
    val isDynamic = variant == WidgetThemeVariant.MATERIAL_YOU
    val rootBg = when (variant) {
        WidgetThemeVariant.WARM_CREAM -> GlanceModifier.background(ImageProvider(R.drawable.widget_glass_cream))
        WidgetThemeVariant.AMOLED_DARK -> GlanceModifier.background(ImageProvider(R.drawable.widget_glass_dark))
        WidgetThemeVariant.MATERIAL_YOU -> GlanceModifier
            .background(GlanceTheme.colors.widgetBackground)
            .cornerRadius(26.dp)
    }
    val tileBg = when (variant) {
        WidgetThemeVariant.WARM_CREAM -> GlanceModifier.background(ImageProvider(R.drawable.widget_tile_cream))
        WidgetThemeVariant.AMOLED_DARK -> GlanceModifier.background(ImageProvider(R.drawable.widget_tile_dark))
        WidgetThemeVariant.MATERIAL_YOU -> GlanceModifier
            .background(GlanceTheme.colors.secondaryContainer)
            .cornerRadius(16.dp)
    }
    val ctaBg = when (variant) {
        WidgetThemeVariant.WARM_CREAM -> GlanceModifier.background(ImageProvider(R.drawable.widget_cta_cream))
        WidgetThemeVariant.AMOLED_DARK -> GlanceModifier.background(ImageProvider(R.drawable.widget_cta_dark))
        WidgetThemeVariant.MATERIAL_YOU -> GlanceModifier
            .background(GlanceTheme.colors.primary)
            .cornerRadius(999.dp)
    }
    return WidgetPalette(
        rootBg = rootBg,
        tileBg = tileBg,
        ctaBg = ctaBg,
        textPrimary = when {
            isDynamic -> GlanceTheme.colors.onSurface
            isCream -> ColorProvider(Color(0xFF231F20))
            else -> ColorProvider(Color(0xFFFFFFFF))
        },
        textSecondary = when {
            isDynamic -> GlanceTheme.colors.onSurfaceVariant
            isCream -> ColorProvider(Color(0xFF5C5552))
            else -> ColorProvider(Color(0xFFB8B8CC))
        },
        accentText = when {
            isDynamic -> GlanceTheme.colors.primary
            isCream -> ColorProvider(Color(0xFFB05433))
            else -> ColorProvider(Color(0xFFFFD166))
        },
        ctaText = when {
            isDynamic -> GlanceTheme.colors.onPrimary
            isCream -> ColorProvider(Color(0xFFFFFDF8))
            else -> ColorProvider(Color(0xFF121218))
        },
        emptyDotColor = when {
            isDynamic -> GlanceTheme.colors.surfaceVariant
            isCream -> ColorProvider(Color(0x33231F20))
            else -> ColorProvider(Color(0x33FFFFFF))
        },
        futureDotColor = when {
            isDynamic -> GlanceTheme.colors.outline
            isCream -> ColorProvider(Color(0x18231F20))
            else -> ColorProvider(Color(0x1AFFFFFF))
        },
        isDark = !isCream
    )
}
