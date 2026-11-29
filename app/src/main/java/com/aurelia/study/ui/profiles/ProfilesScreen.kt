package com.aurelia.study.ui.profiles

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
import com.aurelia.study.data.repository.StudyProfile
import org.koin.androidx.compose.koinViewModel

/**
 * Lets the student connect a folder to each profile. The folder is chosen
 * through the system document-tree picker, so Aurelia gets only scoped access.
 */
@Composable
fun ProfilesScreen(
    viewModel: ProfileViewModel = koinViewModel(),
) {
    val context = LocalContext.current
    val profiles by viewModel.profiles.collectAsState()
    val active by viewModel.activeProfile.collectAsState()
    val message by viewModel.message.collectAsState()

    var pendingUri by remember { mutableStateOf<Uri?>(null) }
    var draftName by remember { mutableStateOf("") }
    var renamingId by remember { mutableStateOf<String?>(null) }
    var reconnectingId by remember { mutableStateOf<String?>(null) }

    val pickFolder = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree(),
    ) { uri ->
        if (uri != null) {
            pendingUri = uri
            draftName = reconnectingId
                ?.let { id -> profiles.firstOrNull { it.id == id }?.name }
                ?: (DocumentFile.fromTreeUri(context, uri)?.name ?: "Study")
        }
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
            Text("Profiles", style = MaterialTheme.typography.headlineSmall)
            Button(onClick = { pickFolder.launch(null) }) {
                Text("Connect folder")
            }
        }

        Text(
            "Each profile uses a folder you choose. Files stay there even if the app is uninstalled; you only need to reconnect the folder.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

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

        if (profiles.isEmpty()) {
            Text(
                "No profiles yet. Connect a folder to create your first one.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 24.dp),
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(items = profiles, key = { it.id }) { profile ->
                    ProfileCard(
                        profile = profile,
                        isActive = active?.id == profile.id,
                        onSelect = { viewModel.select(profile.id) },
                        onRename = {
                            renamingId = profile.id
                            draftName = profile.name
                        },
                        onRemove = { viewModel.remove(profile.id) },
                        needsReconnect = !viewModel.hasAccess(profile),
                        onReconnect = {
                            reconnectingId = profile.id
                            pickFolder.launch(null)
                        },
                    )
                }
            }
        }
    }

    pendingUri?.let { uri ->
        AlertDialog(
            onDismissRequest = { pendingUri = null },
            title = { Text("Name this profile") },
            text = {
                OutlinedTextField(
                    value = draftName,
                    onValueChange = { draftName = it },
                    singleLine = true,
                    label = { Text("Profile name") },
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.connectFolder(uri, draftName)
                        pendingUri = null
                        reconnectingId = null
                    },
                ) { Text("Connect") }
            },
            dismissButton = {
                TextButton(onClick = { pendingUri = null }) { Text("Cancel") }
            },
        )
    }

    renamingId?.let { id ->
        AlertDialog(
            onDismissRequest = { renamingId = null },
            title = { Text("Rename profile") },
            text = {
                OutlinedTextField(
                    value = draftName,
                    onValueChange = { draftName = it },
                    singleLine = true,
                    label = { Text("Profile name") },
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
private fun ProfileCard(
    profile: StudyProfile,
    isActive: Boolean,
    onSelect: () -> Unit,
    onRename: () -> Unit,
    onRemove: () -> Unit,
    needsReconnect: Boolean,
    onReconnect: () -> Unit,
) {
    val context = LocalContext.current
    val folderName = runCatching {
        DocumentFile.fromTreeUri(context, Uri.parse(profile.folderUri))?.name
    }.getOrNull() ?: profile.folderUri

    val outline = if (isActive) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.outlineVariant
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onSelect)
            .border(
                width = if (isActive) 2.dp else 1.dp,
                color = outline,
                shape = RoundedCornerShape(16.dp),
            ),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    profile.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                if (isActive) {
                    Text(
                        "Active",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            Text(
                "Folder: $folderName",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (needsReconnect) {
                Text(
                    "Folder access was revoked. Reconnect it to keep using this profile.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (needsReconnect) {
                    TextButton(onClick = onReconnect) { Text("Reconnect") }
                }
                TextButton(onClick = onRename) { Text("Rename") }
                TextButton(onClick = onRemove) { Text("Remove") }
            }
        }
    }
}
