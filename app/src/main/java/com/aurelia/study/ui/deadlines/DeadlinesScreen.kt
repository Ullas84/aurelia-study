package com.aurelia.study.ui.deadlines

import android.app.DatePickerDialog
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.aurelia.study.domain.logic.TodayLogic
import com.aurelia.study.domain.model.ExamEntry
import com.aurelia.study.ui.common.MessageCard
import org.koin.androidx.compose.koinViewModel
import java.util.Calendar

@Composable
fun DeadlinesScreen(
    onBack: () -> Unit,
    viewModel: DeadlinesViewModel = koinViewModel(),
) {
    val exams by viewModel.exams.collectAsState()
    val message by viewModel.message.collectAsState()
    var adding by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<ExamEntry?>(null) }
    var deleting by remember { mutableStateOf<ExamEntry?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onBack) { Text("Back") }
                Spacer(modifier = Modifier.width(4.dp))
                Text("Deadlines", style = MaterialTheme.typography.headlineSmall)
            }
            Button(onClick = { adding = true }) { Text("Add") }
        }

        message?.let { text ->
            MessageCard(
                text = text,
                onDismiss = viewModel::clearMessage,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }

        if (exams.isEmpty()) {
            Text(
                text = "No deadlines yet. Add an exam or fixed date to see a countdown on Today.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(16.dp),
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(items = exams, key = { it.id }) { exam ->
                    DeadlineCard(
                        exam = exam,
                        onEdit = { editing = exam },
                        onDelete = { deleting = exam },
                    )
                }
            }
        }
    }

    if (adding) {
        DeadlineDialog(
            exam = null,
            onDismiss = { adding = false },
            onSave = { title, dateMillis, notes ->
                viewModel.add(title, dateMillis, notes)
                adding = false
            },
        )
    }

    editing?.let { exam ->
        DeadlineDialog(
            exam = exam,
            onDismiss = { editing = null },
            onSave = { title, dateMillis, notes ->
                viewModel.update(exam.id, title, dateMillis, notes)
                editing = null
            },
        )
    }

    deleting?.let { exam ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Delete deadline?") },
            text = {
                Text(
                    "\"${exam.title}\" will be removed from your workspace index. " +
                        "Your documents are not touched.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.delete(exam.id)
                        deleting = null
                    },
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { deleting = null }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun DeadlineCard(
    exam: ExamEntry,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val countdown = TodayLogic.countdownFor(System.currentTimeMillis(), exam.date)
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
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = exam.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = countdown.label,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (countdown.hasPassed) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                )
            }
            Text(
                text = TodayLogic.fullDateLabel(exam.date),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (exam.notes.isNotBlank()) {
                Text(
                    text = exam.notes,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = onEdit) { Text("Edit") }
                TextButton(onClick = onDelete) { Text("Delete") }
            }
        }
    }
}

@Composable
private fun DeadlineDialog(
    exam: ExamEntry?,
    onDismiss: () -> Unit,
    onSave: (String, Long, String) -> Unit,
) {
    val context = LocalContext.current
    var title by remember { mutableStateOf(exam?.title.orEmpty()) }
    var dateMillis by remember {
        mutableStateOf(exam?.date ?: TodayLogic.startOfDay(System.currentTimeMillis()))
    }
    var notes by remember { mutableStateOf(exam?.notes.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (exam == null) "Add deadline" else "Edit deadline") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedButton(
                    onClick = {
                        showDatePicker(context, dateMillis) { picked -> dateMillis = picked }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(TodayLogic.fullDateLabel(dateMillis))
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes (optional)") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(title, dateMillis, notes) },
                enabled = title.isNotBlank(),
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

private fun showDatePicker(
    context: Context,
    initialMillis: Long,
    onPicked: (Long) -> Unit,
) {
    val calendar = Calendar.getInstance().apply { timeInMillis = initialMillis }
    DatePickerDialog(
        context,
        { _, year, month, dayOfMonth ->
            val picked = Calendar.getInstance().apply {
                clear()
                set(year, month, dayOfMonth, 0, 0, 0)
            }.timeInMillis
            onPicked(picked)
        },
        calendar.get(Calendar.YEAR),
        calendar.get(Calendar.MONTH),
        calendar.get(Calendar.DAY_OF_MONTH),
    ).show()
}
