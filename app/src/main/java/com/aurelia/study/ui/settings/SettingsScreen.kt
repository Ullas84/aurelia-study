package com.aurelia.study.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

private data class SettingsEntry(val route: String, val title: String, val subtitle: String)

private val entries = listOf(
    SettingsEntry("theme_picker", "Themes", "Dark and light palettes"),
    SettingsEntry("profiles", "Profiles", "Workspaces for different roles"),
    SettingsEntry("weekly", "Weekly summary", "Reflect on the past week"),
    SettingsEntry("flashcards", "Flashcards", "Review queue and cards"),
    SettingsEntry("backup", "Backup & restore", "Keep your workspace safe"),
)

@Composable
fun SettingsScreen(onNavigate: (String) -> Unit) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        item {
            Text(
                "Settings",
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.padding(20.dp),
            )
        }
        items(items = entries, key = { it.route }) { entry ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onNavigate(entry.route) }
                    .padding(horizontal = 20.dp, vertical = 16.dp),
            ) {
                Text(entry.title, style = MaterialTheme.typography.titleMedium)
                Text(
                    entry.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}
