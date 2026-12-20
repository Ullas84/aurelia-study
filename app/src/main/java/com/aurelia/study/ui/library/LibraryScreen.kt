package com.aurelia.study.ui.library

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.documentfile.provider.DocumentFile
import com.aurelia.study.domain.model.ResourceEntry
import org.koin.androidx.compose.koinViewModel

/** Workspace browser and safe document import. */
@Composable
fun LibraryScreen(
    onOpenResource: (String) -> Unit,
    viewModel: LibraryViewModel = koinViewModel(),
) {
    val context = LocalContext.current
    val entries by viewModel.entries.collectAsState()
    val active by viewModel.activeProfile.collectAsState()
    val message by viewModel.message.collectAsState()

    var renamingId by remember { mutableStateOf<String?>(null) }
    var draftName by remember { mutableStateOf("") }

    val pickDocument = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) {
            val name = DocumentFile.fromSingleUri(context, uri)?.name ?: "Document"
            viewModel.import(uri, name)
        }
    }

    LaunchedEffect(active?.id, active?.lastConnectedAt) {
        viewModel.refresh()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text("Library", style = MaterialTheme.typography.headlineSmall)
                Text(
                    active?.name ?: "No profile connected",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Button(
                onClick = { pickDocument.launch(arrayOf("application/pdf", "*/*")) },
                enabled = active != null,
            ) {
                Text("Import")
            }
        }

        if (active == null) {
            Text(
                "Connect a folder from Settings → Profiles first.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        message?.let { text ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                ),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = { viewModel.clearMessage() }) {
                        Text("OK", color = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                }
            }
        }

        if (active != null && entries.isEmpty()) {
            Text(
                "No resources yet. Import a document to copy it into this folder.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 24.dp),
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(items = entries, key = { it.id }) { entry ->
                    ResourceCard(
                        entry = entry,
                        onOpen = { onOpenResource(entry.id) },
                        onRename = {
                            renamingId = entry.id
                            draftName = entry.displayName
                        },
                        onTrash = { viewModel.trash(entry.id) },
                    )
                }
            }
        }
    }

    renamingId?.let { id ->
        AlertDialog(
            onDismissRequest = { renamingId = null },
            title = { Text("Rename resource") },
            text = {
                OutlinedTextField(
                    value = draftName,
                    onValueChange = { draftName = it },
                    singleLine = true,
                    label = { Text("Display name") },
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.rename(id, draftName)
                        renamingId = null
                    },
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { renamingId = null }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun ResourceCard(
    entry: ResourceEntry,
    onOpen: () -> Unit,
    onRename: () -> Unit,
    onTrash: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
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
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                entry.displayName,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                "${entry.type.uppercase()} · ${entry.relativePath}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = onRename) { Text("Rename") }
                TextButton(onClick = onTrash) { Text("Move to trash") }
            }
        }
    }
}
