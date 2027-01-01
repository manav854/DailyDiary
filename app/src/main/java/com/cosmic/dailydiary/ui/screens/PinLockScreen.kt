package com.cosmic.dailydiary.ui.screens

import com.cosmic.dailydiary.ui.feedback.FeedbackEvent
import com.cosmic.dailydiary.ui.feedback.LocalFeedbackManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cosmic.dailydiary.data.Mood
import com.cosmic.dailydiary.ui.components.GlassAmbientBackground
import com.cosmic.dailydiary.ui.components.GlassPillSurface
import com.cosmic.dailydiary.ui.theme.LocalAccentColor
import com.cosmic.dailydiary.ui.theme.LocalDiaryPalette
import com.cosmic.dailydiary.ui.theme.readableColor
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun PinLockScreen(
    title: String = "Enter your 4-digit PIN",
    subtitle: String = "Your cosmic thoughts are locked",
    hasPin: Boolean = true,
    biometricEnabled: Boolean = false,
    onTriggerBiometric: (() -> Unit)? = null,
    onVerify: (String) -> Boolean,
    onUnlocked: () -> Unit,
    onCancel: (() -> Unit)? = null
) {
    val view = LocalView.current
    val feedback = LocalFeedbackManager.current
    val accent = LocalAccentColor.current
    val palette = LocalDiaryPalette.current
    val scope = rememberCoroutineScope()
    val errorColor = Mood.AWFUL.readableColor(palette.isDark)
    var pin by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }
    var unlockedTriggered by remember { mutableStateOf(false) }
    val shakeX = remember { Animatable(0f) }

    // Auto-trigger biometric prompt once when opening the lock screen
    LaunchedEffect(biometricEnabled) {
        if (biometricEnabled && onTriggerBiometric != null) {
            onTriggerBiometric()
        }
    }

    fun handleDigit(digit: String) {
        if (unlockedTriggered || pin.length >= 4) return
        feedback.play(FeedbackEvent.TAP, view)
        errorText = null
        pin += digit
        if (pin.length == 4) {
            if (onVerify(pin)) {
                unlockedTriggered = true
                pin = ""
                feedback.play(FeedbackEvent.SAVE_CHIME, view)
                onUnlocked()
            } else {
                feedback.play(FeedbackEvent.ERROR, view)
                errorText = "Wrong PIN. Try again."
                pin = ""
                scope.launch {
                    shakeX.snapTo(22f)
                    shakeX.animateTo(
                        targetValue = 0f,
                        animationSpec = spring(dampingRatio = 0.2f, stiffness = Spring.StiffnessHigh)
                    )
                }
            }
        }
    }

    GlassAmbientBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Spacer(modifier = Modifier.height(16.dp))
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                listOf(accent.copy(alpha = 0.28f), palette.glassFillBottom)
                            )
                        )
                        .border(1.5.dp, accent, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (!hasPin && biometricEnabled) Icons.Rounded.Fingerprint else Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(30.dp)
                    )
                }
                Text(
                    text = if (!hasPin && biometricEnabled) "Unlock DailyDiary" else title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = palette.textPrimary,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = if (!hasPin && biometricEnabled) "Use your fingerprint or face to unlock" else subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary,
                    textAlign = TextAlign.Center
                )

                if (hasPin) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(18.dp),
                        modifier = Modifier.offset { IntOffset(shakeX.value.roundToInt(), 0) }
                    ) {
                        repeat(4) { index ->
                            val filled = index < pin.length
                            Box(
                                modifier = Modifier
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(if (filled) accent else palette.glassChipFill)
                                    .border(
                                        width = 1.5.dp,
                                        color = when {
                                            errorText != null -> errorColor
                                            filled -> accent
                                            else -> palette.glassBorderTop
                                        },
                                        shape = CircleShape
                                    )
                            )
                        }
                    }
                    Text(
                        text = errorText ?: " ",
                        style = MaterialTheme.typography.labelMedium,
                        color = errorColor
                    )
                } else {
                    Spacer(modifier = Modifier.height(32.dp))
                    GlassPillSurface(
                        accentTint = accent,
                        onClick = { onTriggerBiometric?.invoke() }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Rounded.Fingerprint, contentDescription = null, tint = accent, modifier = Modifier.size(24.dp))
                            Text("Unlock with Biometrics", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                        }
                    }
                }
            }

            if (hasPin) {
                Spacer(modifier = Modifier.height(16.dp))
                Column(
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    val rows = listOf(
                        listOf("1", "2", "3"),
                        listOf("4", "5", "6"),
                        listOf("7", "8", "9"),
                        listOf("LEFT", "0", "DEL")
                    )
                    val keyBorder = Brush.linearGradient(
                        listOf(palette.glassBorderTop, palette.glassBorderBottom)
                    )
                    rows.forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                            row.forEach { key ->
                                when (key) {
                                    "LEFT" -> {
                                        if (biometricEnabled && onTriggerBiometric != null) {
                                            Box(
                                                modifier = Modifier
                                                    .size(68.dp)
                                                    .clip(CircleShape)
                                                    .background(accent.copy(alpha = 0.16f))
                                                    .border(1.dp, accent.copy(alpha = 0.5f), CircleShape)
                                                    .clickable { onTriggerBiometric() },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Fingerprint,
                                                    contentDescription = "Unlock with biometrics",
                                                    tint = accent,
                                                    modifier = Modifier.size(28.dp)
                                                )
                                            }
                                        } else if (onCancel != null) {
                                            Box(
                                                modifier = Modifier
                                                    .size(68.dp)
                                                    .clip(CircleShape)
                                                    .clickable { onCancel() },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text("Cancel", style = MaterialTheme.typography.labelMedium, color = palette.textMuted)
                                            }
                                        } else {
                                            Spacer(modifier = Modifier.size(68.dp))
                                        }
                                    }
                                    "DEL" -> {
                                        Box(
                                            modifier = Modifier
                                                .size(68.dp)
                                                .clip(CircleShape)
                                                .background(palette.glassFillTop)
                                                .border(1.dp, keyBorder, CircleShape)
                                                .clickable {
                                                    if (!unlockedTriggered && pin.isNotEmpty()) {
                                                        feedback.play(FeedbackEvent.TAP, view)
                                                        pin = pin.dropLast(1)
                                                    }
                                                },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.Backspace,
                                                contentDescription = "Delete digit",
                                                tint = palette.textSecondary
                                            )
                                        }
                                    }
                                    else -> {
                                        Box(
                                            modifier = Modifier
                                                .size(68.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    Brush.verticalGradient(
                                                        listOf(palette.glassFillTop, palette.glassFillBottom)
                                                    )
                                                )
                                                .border(1.dp, keyBorder, CircleShape)
                                                .clickable { handleDigit(key) },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = key,
                                                fontSize = 23.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = palette.textPrimary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
