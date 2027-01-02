package com.cosmic.dailydiary.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class QuickCaptureWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = QuickCaptureWidget()
}

/**
 * Widget 2: Quick Capture Dock (4x1 default, resizable down to 2x1).
 * One-tap shortcuts straight into Write, Dictate, Voice Memo, or Camera Photo.
 * When App Lock is enabled, opens the isolated Write-Only Composer without requiring unlock.
 */
class QuickCaptureWidget : GlanceAppWidget() {

    companion object {
        private val COMPACT_2X1 = DpSize(110.dp, 56.dp)
        private val WIDE_4X1 = DpSize(240.dp, 56.dp)
    }

    override val sizeMode: SizeMode = SizeMode.Responsive(
        setOf(COMPACT_2X1, WIDE_4X1)
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val appContext = context.applicationContext
        val themeVariant = withContext(Dispatchers.IO) {
            val snapshot = WidgetRuntime.loadSnapshot(appContext)
            WidgetStateMapper.resolveThemeVariant(
                widgetThemeMode = snapshot.prefs.widgetThemeMode,
                appThemeStyle = snapshot.prefs.themeStyle,
                appThemeMode = snapshot.prefs.themeMode,
                isSystemDark = snapshot.isSystemDark,
                sdkInt = snapshot.sdkInt
            )
        }

        val intents = QuickCaptureMode.entries.associateWith { mode ->
            WidgetRuntime.buildLaunchIntent(appContext, mode.action)
        }

        provideContent {
            GlanceTheme {
                QuickCaptureDockContent(themeVariant = themeVariant, intents = intents)
            }
        }
    }
}

@Composable
private fun QuickCaptureDockContent(
    themeVariant: WidgetThemeVariant,
    intents: Map<QuickCaptureMode, android.content.Intent>
) {
    val size = LocalSize.current
    val showLabels = size.width >= 210.dp
    val colors = rememberWidgetPalette(themeVariant)

    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .then(colors.rootBg)
            .padding(horizontal = 8.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = GlanceModifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            QuickCaptureMode.entries.forEachIndexed { idx, mode ->
                if (idx > 0) Spacer(modifier = GlanceModifier.width(if (showLabels) 6.dp else 4.dp))
                val targetIntent = intents.getValue(mode)
                val tileModifier = if (mode == QuickCaptureMode.WRITE) {
                    GlanceModifier.defaultWeight().fillMaxHeight().then(colors.ctaBg)
                } else {
                    GlanceModifier.defaultWeight().fillMaxHeight().then(colors.tileBg)
                }
                val textColor = if (mode == QuickCaptureMode.WRITE) colors.ctaText else colors.textPrimary

                Box(
                    modifier = tileModifier
                        .clickable(actionStartActivity(targetIntent))
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = mode.emoji,
                            style = TextStyle(fontSize = if (showLabels) 16.sp else 17.sp)
                        )
                        if (showLabels) {
                            Text(
                                text = mode.label,
                                style = TextStyle(
                                    color = textColor,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}
