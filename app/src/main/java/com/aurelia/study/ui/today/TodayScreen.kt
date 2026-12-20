@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.aurelia.study.ui.today

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.aurelia.study.domain.logic.NextAction
import com.aurelia.study.domain.logic.TodayLogic
import com.aurelia.study.domain.logic.UpcomingDeadline
import com.aurelia.study.domain.model.CheckInChoices
import com.aurelia.study.domain.model.CheckInRecord
import com.aurelia.study.ui.common.MessageCard
import org.koin.androidx.compose.koinViewModel

@Composable
fun TodayScreen(
    onManageDeadlines: () -> Unit,
    onOpenProfiles: () -> Unit,
    viewModel: TodayViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val message by viewModel.message.collectAsState()
    var showCheckInDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { TodayHeader(state) }

        message?.let { text ->
            item { MessageCard(text = text, onDismiss = viewModel::clearMessage) }
        }

        when {
            state.isLoading -> {
                item {
                    Text(
                        text = "Loading your workspace…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            !state.hasProfile -> {
                item {
                    SetupCard(
                        title = "No profile connected yet",
                        body = "Choose a folder for your studies in Settings → Profiles. " +
                            "Everything is saved there, not in the app's private storage.",
                        buttonLabel = "Open profiles",
                        onClick = onOpenProfiles,
                    )
                }
            }

            !state.hasFolderAccess -> {
                item {
                    SetupCard(
                        title = "Folder access needs reconnecting",
                        body = "Aurelia no longer has permission to read \"${state.profileName}\". " +
                            "Reconnect the same folder from Settings → Profiles and your data will be there.",
                        buttonLabel = "Reconnect folder",
                        onClick = onOpenProfiles,
                    )
                }
            }

            else -> {
                item { CountdownCard(nearest = state.nearest, onManageDeadlines = onManageDeadlines) }
                item { NextActionCard(action = state.nextAction) }
                item {
                    UpcomingCard(
                        upcoming = state.upcoming,
                        onManageDeadlines = onManageDeadlines,
                    )
                }
                item {
                    TimerCard(
                        timer = state.timer,
                        focusedMinutesToday = state.focusedMinutesToday,
                        onStart = viewModel::startTimer,
                        onPause = viewModel::pauseTimer,
                        onReset = viewModel::resetTimer,
                        onPreset = viewModel::selectPreset,
                    )
                }
                item {
                    CheckInCard(
                        checkIn = state.checkIn,
                        onEdit = { showCheckInDialog = true },
                        onClear = viewModel::clearTodayCheckIn,
                    )
                }
            }
        }
    }

    if (showCheckInDialog) {
        CheckInDialog(
            existing = state.checkIn,
            onDismiss = { showCheckInDialog = false },
            onSave = { choice, note ->
                viewModel.setTodayCheckIn(choice, note)
                showCheckInDialog = false
            },
            onClear = {
                viewModel.clearTodayCheckIn()
                showCheckInDialog = false
            },
        )
    }
}

@Composable
private fun TodayHeader(state: TodayUiState) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = "Today",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.SemiBold,
        )
        if (state.todayLabel.isNotBlank()) {
            Text(
                text = state.todayLabel,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (state.profileName.isNotBlank()) {
            Text(
                text = state.profileName,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun SetupCard(
    title: String,
    body: String,
    buttonLabel: String,
    onClick: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant,
                RoundedCornerShape(16.dp),
            ),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(onClick = onClick) { Text(buttonLabel) }
        }
    }
}

@Composable
private fun CountdownCard(
    nearest: UpcomingDeadline?,
    onManageDeadlines: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant,
                RoundedCornerShape(16.dp),
            ),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = "NEAREST DEADLINE",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            if (nearest == null) {
                Text(
                    text = "Nothing scheduled",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "Add an exam or fixed date to see an honest countdown here.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedButton(onClick = onManageDeadlines) { Text("Add a deadline") }
            } else {
                Text(
                    text = nearest.exam.title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = nearest.countdown.label,
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = TodayLogic.fullDateLabel(nearest.exam.date),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (nearest.countdown.isToday) {
                    Text(
                        text = nearest.countdown.detail,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (nearest.exam.notes.isNotBlank()) {
                    Text(
                        text = nearest.exam.notes,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(onClick = onManageDeadlines) { Text("Manage deadlines") }
            }
        }
    }
}

@Composable
private fun NextActionCard(action: NextAction?) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
        ),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = "SUGGESTED NEXT ACTION",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            if (action == null) {
                Text(
                    text = "Add a deadline and Aurelia will suggest what to review next.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            } else {
                Text(
                    text = action.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                Text(
                    text = action.detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
        }
    }
}

@Composable
private fun UpcomingCard(
    upcoming: List<UpcomingDeadline>,
    onManageDeadlines: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant,
                RoundedCornerShape(16.dp),
            ),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Upcoming",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                TextButton(onClick = onManageDeadlines) { Text("Manage") }
            }
            if (upcoming.isEmpty()) {
                Text(
                    text = "Nothing scheduled yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                upcoming.forEach { item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.exam.title,
                                style = MaterialTheme.typography.bodyLarge,
                            )
                            Text(
                                text = TodayLogic.fullDateLabel(item.exam.date),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            text = item.countdown.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (item.countdown.isToday) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TimerCard(
    timer: FocusTimerState,
    focusedMinutesToday: Int,
    onStart: () -> Unit,
    onPause: () -> Unit,
    onReset: () -> Unit,
    onPreset: (Int) -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant,
                RoundedCornerShape(16.dp),
            ),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "Focus timer",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FocusTimerState.PRESETS.forEach { minutes ->
                    FilterChip(
                        selected = timer.presetMinutes == minutes,
                        onClick = { onPreset(minutes) },
                        enabled = !timer.isRunning,
                        label = { Text("$minutes min") },
                    )
                }
            }
            Text(
                text = TodayLogic.formatClock(timer.remainingMillis),
                style = MaterialTheme.typography.displayMedium,
                fontWeight = FontWeight.SemiBold,
            )
            LinearProgressIndicator(
                progress = { timer.progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = if (timer.isRunning) onPause else onStart) {
                    Text(
                        when {
                            timer.isRunning -> "Pause"
                            timer.isPaused -> "Resume"
                            else -> "Start"
                        },
                    )
                }
                OutlinedButton(
                    onClick = onReset,
                    enabled = timer.isRunning || timer.remainingMillis < timer.totalMillis,
                ) {
                    Text("Reset")
                }
            }
            Text(
                text = if (focusedMinutesToday > 0) {
                    "Focused today: ${TodayLogic.formatFocusTime(focusedMinutesToday)}"
                } else {
                    "No focus sessions logged today."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = "Completed sessions are saved to your workspace automatically.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun CheckInCard(
    checkIn: CheckInRecord?,
    onEdit: () -> Unit,
    onClear: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant,
                RoundedCornerShape(16.dp),
            ),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "Daily check-in",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            if (checkIn == null) {
                Text(
                    text = "Not recorded today. A blank day stays blank — it is never counted as zero.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedButton(onClick = onEdit) { Text("Check in") }
            } else {
                Text(
                    text = "Today: ${checkIn.choice}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                )
                if (checkIn.note.isNotBlank()) {
                    Text(
                        text = checkIn.note,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = onEdit) { Text("Edit") }
                    TextButton(onClick = onClear) { Text("Clear today") }
                }
            }
        }
    }
}

@Composable
private fun CheckInDialog(
    existing: CheckInRecord?,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit,
    onClear: () -> Unit,
) {
    var choice by remember {
        mutableStateOf(existing?.choice?.takeIf { TodayLogic.isValidCheckIn(it) })
    }
    var note by remember { mutableStateOf(existing?.note.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Daily check-in") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "How did today feel? Pick one. There is no ranking and no streak to keep.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CheckInChip(
                        label = CheckInChoices.FULL,
                        selected = choice == CheckInChoices.FULL,
                        modifier = Modifier.weight(1f),
                        onSelect = { choice = it },
                    )
                    CheckInChip(
                        label = CheckInChoices.MEDIUM,
                        selected = choice == CheckInChoices.MEDIUM,
                        modifier = Modifier.weight(1f),
                        onSelect = { choice = it },
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CheckInChip(
                        label = CheckInChoices.LOW,
                        selected = choice == CheckInChoices.LOW,
                        modifier = Modifier.weight(1f),
                        onSelect = { choice = it },
                    )
                    CheckInChip(
                        label = CheckInChoices.F_TIER,
                        selected = choice == CheckInChoices.F_TIER,
                        modifier = Modifier.weight(1f),
                        onSelect = { choice = it },
                    )
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { value ->
                        if (value.length <= TodayLogic.MAX_CHECK_IN_NOTE) note = value
                    },
                    label = { Text("Note (optional)") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { choice?.let { onSave(it, note) } },
                enabled = choice != null,
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            Row {
                if (existing != null) {
                    TextButton(onClick = onClear) { Text("Clear") }
                }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        },
    )
}

@Composable
private fun CheckInChip(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onSelect: (String) -> Unit,
) {
    FilterChip(
        selected = selected,
        onClick = { onSelect(label) },
        label = { Text(label) },
        modifier = modifier,
    )
}
