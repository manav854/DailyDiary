package com.cosmic.dailydiary.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.cosmic.dailydiary.data.ActivityType
import com.cosmic.dailydiary.data.Mood
import com.cosmic.dailydiary.ui.TodayUiState
import com.cosmic.dailydiary.ui.theme.CosmicCardElevated
import com.cosmic.dailydiary.ui.theme.CosmicCardSurface
import com.cosmic.dailydiary.ui.theme.CosmicCoral
import com.cosmic.dailydiary.ui.theme.CosmicDeepNavy
import com.cosmic.dailydiary.ui.theme.CosmicGold
import com.cosmic.dailydiary.ui.theme.CosmicOutline
import com.cosmic.dailydiary.ui.theme.CosmicTeal
import com.cosmic.dailydiary.ui.theme.CosmicTextPrimary
import com.cosmic.dailydiary.ui.theme.CosmicTextSecondary
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TodayScreen(
    state: TodayUiState,
    onSelectMood: (Mood) -> Unit,
    onToggleActivity: (ActivityType) -> Unit,
    onNoteChange: (String) -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()
    val dateFormatter = DateTimeFormatter.ofPattern("EEEE, MMM d")

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Cosmic greeting header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = state.date.format(dateFormatter),
                    style = MaterialTheme.typography.labelMedium,
                    color = CosmicGold
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "How's your orbit today?",
                    style = MaterialTheme.typography.headlineMedium
                )
            }
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(listOf(CosmicCoral, CosmicGold))
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = CosmicDeepNavy,
                    modifier = Modifier.size(24.dp)
                )
            }
        }

        // Mood selector card
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = CosmicCardSurface),
            border = BorderStroke(1.dp, CosmicOutline)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "Pick your mood",
                    style = MaterialTheme.typography.titleMedium
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Mood.entries.forEach { mood ->
                        val isSelected = state.selectedMood == mood
                        val scale by animateFloatAsState(
                            targetValue = if (isSelected) 1.12f else 1f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessMedium
                            ),
                            label = "moodScale"
                        )
                        val bgColor by animateColorAsState(
                            targetValue = if (isSelected) mood.color else CosmicCardElevated,
                            label = "moodBg"
                        )
                        val iconTint by animateColorAsState(
                            targetValue = if (isSelected) CosmicDeepNavy else mood.color,
                            label = "moodIcon"
                        )

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .scale(scale)
                                .clip(RoundedCornerShape(18.dp))
                                .clickable { onSelectMood(mood) }
                                .padding(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(50.dp)
                                    .clip(CircleShape)
                                    .background(bgColor),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = mood.icon,
                                    contentDescription = mood.label,
                                    tint = iconTint,
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = mood.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isSelected) mood.color else CosmicTextSecondary,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }
                state.selectedMood?.let { selected ->
                    Text(
                        text = "Orbit status: ${selected.cosmicTag}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = selected.color,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // Multi-select activities card
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = CosmicCardSurface),
            border = BorderStroke(1.dp, CosmicOutline)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "What filled your day?",
                    style = MaterialTheme.typography.titleMedium
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ActivityType.entries.forEach { activity ->
                        val selected = activity in state.selectedActivities
                        FilterChip(
                            selected = selected,
                            onClick = { onToggleActivity(activity) },
                            label = {
                                Text(
                                    text = activity.label,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = activity.icon,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            shape = RoundedCornerShape(14.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = CosmicCardElevated,
                                labelColor = CosmicTextPrimary,
                                iconColor = CosmicTextSecondary,
                                selectedContainerColor = CosmicTeal,
                                selectedLabelColor = CosmicDeepNavy,
                                selectedLeadingIconColor = CosmicDeepNavy
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                borderColor = CosmicOutline,
                                selectedBorderColor = CosmicTeal
                            )
                        )
                    }
                }
            }
        }

        // Daily Kurzgesagt-style prompt card
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = CosmicCardSurface),
            border = BorderStroke(1.dp, CosmicGold.copy(alpha = 0.45f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    color = CosmicGold.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(50)
                ) {
                    Text(
                        text = "DAILY COSMIC PROMPT",
                        style = MaterialTheme.typography.labelMedium,
                        color = CosmicGold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                }
                Text(
                    text = state.prompt,
                    style = MaterialTheme.typography.titleMedium,
                    color = CosmicTextPrimary
                )
                OutlinedTextField(
                    value = state.note,
                    onValueChange = onNoteChange,
                    placeholder = {
                        Text(
                            text = "Write a few thoughts from your corner of the universe...",
                            color = CosmicTextSecondary.copy(alpha = 0.7f)
                        )
                    },
                    minLines = 4,
                    maxLines = 8,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CosmicGold,
                        unfocusedBorderColor = CosmicOutline,
                        focusedContainerColor = CosmicCardElevated,
                        unfocusedContainerColor = CosmicCardElevated,
                        cursorColor = CosmicGold,
                        focusedTextColor = CosmicTextPrimary,
                        unfocusedTextColor = CosmicTextPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // Save button
        Button(
            onClick = onSave,
            enabled = state.selectedMood != null,
            shape = RoundedCornerShape(18.dp),
            contentPadding = PaddingValues(vertical = 16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = CosmicGold,
                contentColor = CosmicDeepNavy,
                disabledContainerColor = CosmicCardElevated,
                disabledContentColor = CosmicTextSecondary.copy(alpha = 0.5f)
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(
                imageVector = Icons.Rounded.RocketLaunch,
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (state.existingEntryId != 0L) "Update Entry" else "Save Entry",
                style = MaterialTheme.typography.titleMedium,
                color = if (state.selectedMood != null) CosmicDeepNavy else CosmicTextSecondary.copy(alpha = 0.5f)
            )
        }

        AnimatedVisibility(
            visible = state.savedBannerVisible,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Surface(
                color = CosmicTeal.copy(alpha = 0.16f),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, CosmicTeal.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = CosmicTeal
                    )
                    Text(
                        text = "Saved to your cosmic log!",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color(0xFFD7FFF2)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
    }
}
