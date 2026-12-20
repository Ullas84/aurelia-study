package com.aurelia.study.data.repository

import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import com.aurelia.study.data.workspace.WorkspaceManager
import com.aurelia.study.domain.model.AnnotationsFile
import kotlinx.coroutines.flow.first
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** Reads and writes files/<uuid>.annotations.json inside the workspace. */
class PdfAnnotationRepository(
    private val workspace: WorkspaceManager,
    private val profiles: ProfileRepository,
) {

    private val json = Json { ignoreUnknownKeys = true }

    private suspend fun activeRoot(): DocumentFile? =
        profiles.activeProfile.first()?.let { Uri.parse(it.folderUri) }?.let { workspace.root(it) }

    suspend fun load(resourceId: String): AnnotationsFile {
        val root = activeRoot() ?: return AnnotationsFile(resourceId)
        val raw = workspace.readText(root, WorkspaceManager.annotationsPathFor(resourceId))
            ?: return AnnotationsFile(resourceId)
        return runCatching { json.decodeFromString<AnnotationsFile>(raw) }
            .getOrDefault(AnnotationsFile(resourceId))
    }

    suspend fun save(file: AnnotationsFile): Boolean {
        val root = activeRoot() ?: return false
        return workspace.writeText(
            root,
            WorkspaceManager.annotationsPathFor(file.resourceId),
            json.encodeToString(file),
        )
    }
}
