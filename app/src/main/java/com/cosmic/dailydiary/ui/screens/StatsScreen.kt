package com.cosmic.dailydiary.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.cosmic.dailydiary.data.Mood
import com.cosmic.dailydiary.ui.StatsUiState
import com.cosmic.dailydiary.ui.theme.CosmicCardElevated
import com.cosmic.dailydiary.ui.theme.CosmicCardSurface
import com.cosmic.dailydiary.ui.theme.CosmicCoral
import com.cosmic.dailydiary.ui.theme.CosmicDeepNavy
import com.cosmic.dailydiary.ui.theme.CosmicGold
import com.cosmic.dailydiary.ui.theme.CosmicOutline
import com.cosmic.dailydiary.ui.theme.CosmicTeal
import com.cosmic.dailydiary.ui.theme.CosmicTextPrimary
import com.cosmic.dailydiary.ui.theme.CosmicTextSecondary

@Composable
fun StatsScreen(
    stats: StatsUiState,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Text(
            text = "Cosmic Stats",
            style = MaterialTheme.typography.headlineMedium
        )

        // Streak highlight card
        Card(
            shape = RoundedCornerShape(26.dp),
            colors = CardDefaults.cardColors(containerColor = CosmicCardSurface),
            border = BorderStroke(1.dp, CosmicCoral.copy(alpha = 0.55f))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "CURRENT STREAK",
                        style = MaterialTheme.typography.labelMedium,
                        color = CosmicCoral
                    )
                    Text(
                        text = "${stats.currentStreak} ${if (stats.currentStreak == 1) "day" else "days"}",
                        style = MaterialTheme.typography.headlineMedium
                    )
                    Text(
                        text = "Best: ${stats.longestStreak} days • Total: ${stats.totalEntries} entries",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                Box(
                    modifier = Modifier
                        .size(58.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(CosmicCoral, CosmicGold))),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LocalFireDepartment,
                        contentDescription = null,
                        tint = CosmicDeepNavy,
                        modifier = Modifier.size(32.dp)
                    )
                }
            }
        }

        // Mood breakdown chart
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoGraph,
                        contentDescription = null,
                        tint = CosmicTeal
                    )
                    Text(
                        text = "Mood Breakdown",
                        style = MaterialTheme.typography.titleLarge
                    )
                }

                val maxCount = (stats.moodCounts.values.maxOrNull() ?: 1).coerceAtLeast(1)

                Mood.entries.forEach { mood ->
                    val count = stats.moodCounts[mood] ?: 0
                    val targetFraction = if (stats.totalEntries == 0) 0f else count.toFloat() / maxCount.toFloat()
                    val animatedFraction by animateFloatAsState(
                        targetValue = targetFraction,
                        animationSpec = tween(durationMillis = 500),
                        label = "bar_${mood.name}"
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = mood.icon,
                            contentDescription = mood.label,
                            tint = mood.color,
                            modifier = Modifier.size(24.dp)
                        )
                        Text(
                            text = mood.label,
                            style = MaterialTheme.typography.bodyMedium,
                            color = CosmicTextPrimary,
                            modifier = Modifier.weight(0.24f)
                        )
                        Box(
                            modifier = Modifier
                                .weight(0.62f)
                                .height(16.dp)
                                .clip(RoundedCornerShape(50))
                                .background(CosmicCardElevated)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(animatedFraction)
                                    .clip(RoundedCornerShape(50))
                                    .background(mood.color)
                            )
                        }
                        Text(
                            text = count.toString(),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = CosmicTextPrimary,
                            modifier = Modifier.weight(0.14f)
                        )
                    }
                }
            }
        }

        // Top activities card
        if (stats.topActivities.isNotEmpty()) {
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
                        text = "Top Activities",
                        style = MaterialTheme.typography.titleLarge
                    )
                    stats.topActivities.forEach { (activity, count) ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = activity.icon,
                                    contentDescription = null,
                                    tint = CosmicGold,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = activity.label,
                                    style = MaterialTheme.typography.bodyLarge
                                )
                            }
                            Text(
                                text = "$count×",
                                style = MaterialTheme.typography.titleMedium,
                                color = CosmicTeal
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
    }
}
