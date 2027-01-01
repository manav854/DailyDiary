package com.cosmic.dailydiary.ui.screens

import com.cosmic.dailydiary.ui.feedback.FeedbackEvent
import com.cosmic.dailydiary.ui.feedback.LocalFeedbackManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.cosmic.dailydiary.data.ActivityEntity
import com.cosmic.dailydiary.data.GoalEntity
import com.cosmic.dailydiary.data.GoalPeriod
import com.cosmic.dailydiary.ui.GoalProgress
import com.cosmic.dailydiary.ui.components.GlassCard
import com.cosmic.dailydiary.ui.components.GlassPillSurface
import com.cosmic.dailydiary.ui.theme.DestructiveRed
import com.cosmic.dailydiary.ui.theme.FlameTextLight
import com.cosmic.dailydiary.ui.theme.LocalAccentColor
import com.cosmic.dailydiary.ui.theme.LocalDiaryPalette
import com.cosmic.dailydiary.ui.theme.MoodAwfulCrimson
import com.cosmic.dailydiary.ui.theme.MoodRadCoral

@Composable
fun GoalsScreen(
    goalProgressList: List<GoalProgress>,
    activities: List<ActivityEntity>,
    onAddGoal: (title: String, activityKey: String, period: GoalPeriod, targetCount: Int) -> Unit,
    onUpdateGoal: (GoalEntity) -> Unit,
    onSetArchived: (GoalEntity, Boolean) -> Unit,
    onDeleteGoal: (GoalEntity) -> Unit,
    onQuickLog: (GoalEntity) -> Unit,
    bottomContentPadding: Dp = 116.dp,
    modifier: Modifier = Modifier
) {
    val view = LocalView.current
    val feedback = LocalFeedbackManager.current
    val accent = LocalAccentColor.current
    val palette = LocalDiaryPalette.current
    var showCreateDialog by remember { mutableStateOf(false) }
    var editingGoal by remember { mutableStateOf<GoalEntity?>(null) }
    var showArchived by remember { mutableStateOf(false) }

    val activeGoals = remember(goalProgressList) { goalProgressList.filter { !it.goal.isArchived } }
    val archivedGoals = remember(goalProgressList) { goalProgressList.filter { it.goal.isArchived } }
    val completedCount = remember(activeGoals) { activeGoals.count { it.isCompletedThisPeriod } }
    val bestStreak = remember(activeGoals) { activeGoals.maxOfOrNull { it.currentStreak } ?: 0 }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "HABITS & TARGETS",
                    style = MaterialTheme.typography.labelMedium,
                    color = accent
                )
                Text(
                    text = "Goals",
                    style = MaterialTheme.typography.displaySmall,
                    color = palette.textPrimary
                )
            }
            GlassPillSurface(
                accentTint = accent,
                onClick = { showCreateDialog = true }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "New goal",
                        tint = accent,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "New Goal",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // KPI Bento strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            GlassCard(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                shape = RoundedCornerShape(24.dp),
                accentTint = accent,
                contentPadding = 14.dp
            ) {
                Text("COMPLETED", style = MaterialTheme.typography.labelMedium, color = palette.textMuted)
                Text(
                    text = "$completedCount / ${activeGoals.size}",
                    style = MaterialTheme.typography.headlineMedium,
                    color = accent
                )
                Text("active targets", style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
            }
            GlassCard(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                shape = RoundedCornerShape(24.dp),
                accentTint = MoodRadCoral,
                contentPadding = 14.dp
            ) {
                Text("BEST STREAK", style = MaterialTheme.typography.labelMedium, color = palette.textMuted)
                Text(
                    text = bestStreak.toString(),
                    style = MaterialTheme.typography.headlineMedium,
                    color = if (palette.isDark) MoodRadCoral else FlameTextLight
                )
                Text("periods in a row", style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
            }
        }

        if (activeGoals.isEmpty()) {
            GlassCard(contentPadding = 24.dp) {
                Text(
                    text = "Build gentle daily or weekly habits linked to your activities — like \"Exercise 4 days/week\" or \"Meditate daily\".",
                    style = MaterialTheme.typography.bodyLarge,
                    color = palette.textSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(6.dp))
                Button(
                    onClick = { showCreateDialog = true },
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent,
                        contentColor = palette.onAccent
                    ),
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Create your first goal")
                }
            }
        } else {
            activeGoals.forEach { progress ->
                GoalCard(
                    progress = progress,
                    onQuickLog = {
                        feedback.play(FeedbackEvent.TAP, view)
                        onQuickLog(progress.goal)
                    },
                    onEdit = { editingGoal = progress.goal },
                    onToggleArchive = { onSetArchived(progress.goal, true) },
                    onDelete = { onDeleteGoal(progress.goal) }
                )
            }
        }

        if (archivedGoals.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { showArchived = !showArchived }
                    .padding(vertical = 6.dp, horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Archived Goals (${archivedGoals.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.textSecondary
                )
                Icon(
                    imageVector = if (showArchived) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                    contentDescription = null,
                    tint = palette.textSecondary
                )
            }
            AnimatedVisibility(visible = showArchived) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    archivedGoals.forEach { progress ->
                        GoalCard(
                            progress = progress,
                            onQuickLog = { onQuickLog(progress.goal) },
                            onEdit = { editingGoal = progress.goal },
                            onToggleArchive = { onSetArchived(progress.goal, false) },
                            onDelete = { onDeleteGoal(progress.goal) }
                        )
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        GoalEditorDialog(
            existing = null,
            activities = activities.filter { !it.isArchived },
            onDismiss = { showCreateDialog = false },
            onSave = { title, actKey, period, target ->
                onAddGoal(title, actKey, period, target)
            }
        )
    }

    editingGoal?.let { existing ->
        GoalEditorDialog(
            existing = existing,
            activities = activities,
            onDismiss = { editingGoal = null },
            onSave = { title, actKey, period, target ->
                onUpdateGoal(
                    existing.copy(
                        title = title,
                        activityKey = actKey,
                        period = period.name,
                        targetCount = target
                    )
                )
            }
        )
    }
}

@Composable
private fun GoalCard(
    progress: GoalProgress,
    onQuickLog: () -> Unit,
    onEdit: () -> Unit,
    onToggleArchive: () -> Unit,
    onDelete: () -> Unit
) {
    val palette = LocalDiaryPalette.current
    val accent = LocalAccentColor.current
    val goal = progress.goal
    val target = goal.targetCount.coerceAtLeast(1)
    val targetFraction = (progress.completedCount.toFloat() / target.toFloat()).coerceIn(0f, 1f)
    val animatedFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = tween(durationMillis = 550),
        label = "goalRing_${goal.id}"
    )
    val ringColor = if (progress.isCompletedThisPeriod) palette.statusGreen else accent
    val unitLabel = if (goal.periodEnum == GoalPeriod.DAILY) "d" else "w"
    var confirmDelete by remember { mutableStateOf(false) }

    GlassCard(
        shape = RoundedCornerShape(24.dp),
        accentTint = if (progress.isCompletedThisPeriod) palette.statusGreen else null,
        contentPadding = 16.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Circular progress ring
            Box(
                modifier = Modifier.size(60.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val stroke = 6.dp.toPx()
                    drawArc(
                        color = palette.glassChipFill,
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = Stroke(width = stroke, cap = StrokeCap.Round)
                    )
                    if (animatedFraction > 0f) {
                        drawArc(
                            color = ringColor,
                            startAngle = -90f,
                            sweepAngle = 360f * animatedFraction,
                            useCenter = false,
                            style = Stroke(width = stroke, cap = StrokeCap.Round)
                        )
                    }
                }
                Text(
                    text = "${progress.completedCount}/$target",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textPrimary,
                    fontWeight = FontWeight.Bold
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = goal.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.textPrimary,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                val activityText = progress.activity?.let { "${it.emoji} ${it.label}" } ?: goal.activityKey
                Text(
                    text = "$activityText · ${goal.periodEnum.label}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (progress.currentStreak > 0) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LocalFireDepartment,
                            contentDescription = null,
                            tint = if (palette.isDark) MoodRadCoral else FlameTextLight,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "${progress.currentStreak}$unitLabel streak",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (palette.isDark) MoodRadCoral else FlameTextLight,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Quick-log checkbox button
            if (!goal.isArchived) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(
                            if (progress.isLoggedToday) palette.statusGreen else palette.glassChipFill
                        )
                        .border(
                            width = 1.5.dp,
                            color = if (progress.isLoggedToday) palette.statusGreen else palette.borderSubtle,
                            shape = CircleShape
                        )
                        .clickable(onClick = onQuickLog),
                    contentAlignment = Alignment.Center
                ) {
                    if (progress.isLoggedToday) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "Logged today",
                            tint = palette.onStatusGreen,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onEdit, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Rounded.Edit, contentDescription = "Edit goal", tint = palette.textSecondary, modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = onToggleArchive, modifier = Modifier.size(36.dp)) {
                Icon(
                    imageVector = if (goal.isArchived) Icons.Rounded.Unarchive else Icons.Rounded.Archive,
                    contentDescription = if (goal.isArchived) "Unarchive goal" else "Archive goal",
                    tint = palette.textSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
            IconButton(onClick = { confirmDelete = true }, modifier = Modifier.size(36.dp)) {
                Icon(
                    Icons.Rounded.DeleteOutline,
                    contentDescription = "Delete goal",
                    tint = if (palette.isDark) MoodAwfulCrimson else DestructiveRed,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            containerColor = palette.surface,
            titleContentColor = palette.textPrimary,
            textContentColor = palette.textSecondary,
            title = { Text("Delete goal?", fontWeight = FontWeight.Bold) },
            text = { Text("Remove \"${goal.title}\"? Your diary entries will stay untouched.") },
            confirmButton = {
                Button(
                    onClick = {
                        confirmDelete = false
                        onDelete()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DestructiveRed, contentColor = Color.White)
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) {
                    Text("Cancel", color = palette.textSecondary)
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GoalEditorDialog(
    existing: GoalEntity?,
    activities: List<ActivityEntity>,
    onDismiss: () -> Unit,
    onSave: (title: String, activityKey: String, period: GoalPeriod, targetCount: Int) -> Unit
) {
    val accent = LocalAccentColor.current
    val palette = LocalDiaryPalette.current
    var title by remember(existing) { mutableStateOf(existing?.title ?: "") }
    var selectedPeriod by remember(existing) { mutableStateOf(existing?.periodEnum ?: GoalPeriod.WEEKLY) }
    var selectedActivityKey by remember(existing, activities) {
        mutableStateOf(existing?.activityKey ?: activities.firstOrNull()?.key ?: "EXERCISE")
    }
    var targetCount by remember(existing) { mutableIntStateOf(existing?.targetCount ?: 4) }
    val maxTarget = if (selectedPeriod == GoalPeriod.DAILY) 10 else 7

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        titleContentColor = palette.textPrimary,
        textContentColor = palette.textSecondary,
        title = { Text(if (existing == null) "Create Goal" else "Edit Goal", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { if (it.length <= 40) title = it },
                    label = { Text("Goal title (e.g. Exercise 4x/week)") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accent,
                        unfocusedBorderColor = palette.borderSubtle,
                        focusedContainerColor = palette.surfaceElevated,
                        unfocusedContainerColor = palette.surfaceElevated,
                        cursorColor = accent,
                        focusedTextColor = palette.textPrimary,
                        unfocusedTextColor = palette.textPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Text("FREQUENCY", style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GoalPeriod.entries.forEach { period ->
                        val selected = selectedPeriod == period
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clickable {
                                    selectedPeriod = period
                                    targetCount = if (period == GoalPeriod.DAILY) 1 else targetCount.coerceIn(1, 7)
                                },
                            color = if (selected) accent else palette.surfaceElevated,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, if (selected) accent else palette.borderSubtle)
                        ) {
                            Text(
                                text = period.label,
                                color = if (selected) palette.onAccent else palette.textPrimary,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(vertical = 10.dp)
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (selectedPeriod == GoalPeriod.DAILY) "Times per day" else "Days per week",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textPrimary
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        TextButton(onClick = { targetCount = (targetCount - 1).coerceAtLeast(1) }) {
                            Text("−", style = MaterialTheme.typography.titleLarge, color = accent)
                        }
                        Text(
                            text = targetCount.toString(),
                            style = MaterialTheme.typography.titleLarge,
                            color = palette.textPrimary
                        )
                        TextButton(onClick = { targetCount = (targetCount + 1).coerceAtMost(maxTarget) }) {
                            Text("+", style = MaterialTheme.typography.titleLarge, color = accent)
                        }
                    }
                }

                Text("LINKED ACTIVITY", style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    activities.forEach { act ->
                        val selected = selectedActivityKey == act.key
                        FilterChip(
                            selected = selected,
                            onClick = {
                                selectedActivityKey = act.key
                                if (title.isBlank()) {
                                    title = if (selectedPeriod == GoalPeriod.DAILY) {
                                        "${act.label} daily"
                                    } else {
                                        "${act.label} ${targetCount}x/week"
                                    }
                                }
                            },
                            label = { Text("${act.emoji} ${act.label}", maxLines = 1) },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = palette.surfaceElevated,
                                labelColor = palette.textPrimary,
                                selectedContainerColor = accent,
                                selectedLabelColor = palette.onAccent
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                borderColor = palette.borderSubtle,
                                selectedBorderColor = accent
                            )
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(title.trim(), selectedActivityKey, selectedPeriod, targetCount)
                    onDismiss()
                },
                enabled = title.isNotBlank() && selectedActivityKey.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = palette.onAccent)
            ) {
                Text(if (existing == null) "Create Goal" else "Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = palette.textSecondary)
            }
        }
    )
}
