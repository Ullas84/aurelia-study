package com.aurelia.study.ui.pdf

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.aurelia.study.pdf.AnnotationTool
import org.koin.androidx.compose.koinViewModel

/** Minimal PDF viewing + annotation spike. */
@Composable
fun PdfViewerScreen(
    resourceId: String,
    onBack: () -> Unit,
    viewModel: PdfViewModel = koinViewModel(),
) {
    val ui by viewModel.ui.collectAsState()
    val accent = MaterialTheme.colorScheme.primary.toArgb().toLong() and 0xFFFFFFFFL

    var notePoint by remember { mutableStateOf<Pair<Float, Float>?>(null) }
    var noteText by remember { mutableStateOf("") }

    LaunchedEffect(resourceId) {
        viewModel.open(resourceId)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
        ) {
            Button(onClick = onBack) { Text("Back") }
            Text("PDF", style = MaterialTheme.typography.titleMedium)
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            AnnotationTool.entries.forEach { tool ->
                FilterChip(
                    selected = ui.tool == tool,
                    onClick = { viewModel.setTool(tool) },
                    label = { Text(tool.name.lowercase().replaceFirstChar { it.uppercase() }) },
                )
            }
        }

        ui.message?.let { text ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                ),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text,
                        modifier = Modifier.weight(1f),
                        color = MaterialTheme.colorScheme.onErrorContainer,
                    )
                    TextButton(onClick = { viewModel.clearMessage() }) {
                        Text("OK", color = MaterialTheme.colorScheme.onErrorContainer)
                    }
                }
            }
        }

        if (ui.isLoading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = androidx.compose.ui.Alignment.Center) {
                CircularProgressIndicator()
            }
        } else {
            val bitmap = ui.bitmap
            if (bitmap != null) {
                val ratio = bitmap.width.toFloat() / bitmap.height.toFloat()
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(ratio),
                ) {
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = "Page ${ui.currentPage + 1}",
                        modifier = Modifier.matchParentSize(),
                        contentScale = ContentScale.FillBounds,
                    )
                    AnnotationCanvas(
                        page = ui.currentPage,
                        annotations = ui.annotations,
                        tool = ui.tool,
                        color = accent,
                        onAdd = { viewModel.addAnnotation(it) },
                        onNoteTap = { x, y ->
                            notePoint = x to y
                            noteText = ""
                        },
                        modifier = Modifier.matchParentSize(),
                    )
                }
            } else {
                Text(
                    "No page to display.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
            ) {
                Button(
                    onClick = { viewModel.setPage(ui.currentPage - 1) },
                    enabled = ui.currentPage > 0,
                ) { Text("Previous") }
                Text("${ui.currentPage + 1} / ${ui.pageCount}")
                Button(
                    onClick = { viewModel.setPage(ui.currentPage + 1) },
                    enabled = ui.currentPage < ui.pageCount - 1,
                ) { Text("Next") }
            }
        }
    }

    notePoint?.let { point ->
        val (x, y) = point
        AlertDialog(
            onDismissRequest = { notePoint = null },
            title = { Text("Sticky note") },
            text = {
                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it },
                    label = { Text("Note") },
                    maxLines = 4,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.addNote(x, y, noteText)
                        notePoint = null
                    },
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { notePoint = null }) { Text("Cancel") }
            },
        )
    }
}
