package com.aurelia.study.data.repository

import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import com.aurelia.study.data.cache.ResourceDao
import com.aurelia.study.data.cache.ResourceEntity
import com.aurelia.study.data.workspace.WorkspaceIndexLock
import com.aurelia.study.data.workspace.WorkspaceManager
import com.aurelia.study.domain.model.ResourceEntry
import com.aurelia.study.domain.model.WorkspaceIndex
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

/**
 * Keeps the workspace index.json in sync with the Room cache. The JSON file is
 * the durable copy; Room is the fast query layer.
 */
class ResourceRepository(
    private val workspace: WorkspaceManager,
    private val profiles: ProfileRepository,
    private val resourceDao: ResourceDao,
) {

    private val json = Json { ignoreUnknownKeys = true }

    val resources: Flow<List<ResourceEntry>> = resourceDao.observeAll().map { entities ->
        entities.map { it.toEntry() }
    }

    private suspend fun activeRoot(): DocumentFile? =
        profiles.activeProfile.first()?.let { Uri.parse(it.folderUri) }?.let { workspace.root(it) }

    private fun readIndex(root: DocumentFile): WorkspaceIndex =
        workspace.readText(root, WorkspaceManager.INDEX_PATH)
            ?.let { runCatching { json.decodeFromString<WorkspaceIndex>(it) }.getOrNull() }
            ?: WorkspaceIndex()

    private fun writeIndex(root: DocumentFile, index: WorkspaceIndex): Boolean =
        workspace.writeText(root, WorkspaceManager.INDEX_PATH, json.encodeToString(index))

    /** Rebuilds the Room cache from the workspace sidecar. */
    suspend fun refresh() {
        withContext(Dispatchers.IO) {
            runCatching {
                WorkspaceIndexLock.mutex.withLock {
                    val root = activeRoot() ?: return@withLock
                    val entries = readIndex(root).resources
                    resourceDao.clear()
                    entries.forEach { resourceDao.upsert(it.toEntity()) }
                }
            }
        }
    }

    /** Copies a picked document into the workspace. The original is untouched. */
    suspend fun importDocument(sourceUri: Uri, displayName: String): Result<ResourceEntry> =
        withContext(Dispatchers.IO) {
            WorkspaceIndexLock.mutex.withLock {
                runCatching {
                    val root = activeRoot() ?: error("Connect a profile folder first.")
                    val id = UUID.randomUUID().toString()
                    val relativePath = workspace.copyFileIntoWorkspace(root, sourceUri, id)
                        ?: error("Could not copy that document into the workspace.")

                    val index = readIndex(root)
                    val entry = ResourceEntry(
                        id = id,
                        displayName = displayName.ifBlank { "Document" },
                        relativePath = relativePath,
                    )
                    if (!writeIndex(root, index.copy(resources = index.resources + entry))) {
                        error("The file was copied but the library index could not be saved.")
                    }

                    runCatching { resourceDao.upsert(entry.toEntity()) }
                    entry
                }
            }
        }

    suspend fun find(id: String): ResourceEntry? = withContext(Dispatchers.IO) {
        WorkspaceIndexLock.mutex.withLock {
            activeRoot()?.let { root -> readIndex(root).resources.firstOrNull { it.id == id } }
        }
    }

    suspend fun renameResource(id: String, newName: String) {
        if (newName.isBlank()) return
        withContext(Dispatchers.IO) {
            WorkspaceIndexLock.mutex.withLock {
                val root = activeRoot() ?: return@withLock
                val index = readIndex(root)
                val updated = index.resources.map {
                    if (it.id == id) it.copy(displayName = newName.trim()) else it
                }
                if (writeIndex(root, index.copy(resources = updated))) {
                    runCatching {
                        updated.firstOrNull { it.id == id }?.let { resourceDao.upsert(it.toEntity()) }
                    }
                }
            }
        }
    }

    /** Moves the file into the workspace trash and removes it from the index. */
    suspend fun trashResource(id: String): Result<Unit> = withContext(Dispatchers.IO) {
        WorkspaceIndexLock.mutex.withLock {
            runCatching {
                val root = activeRoot() ?: error("Connect a profile folder first.")
                val index = readIndex(root)
                val target = index.resources.firstOrNull { it.id == id }
                    ?: error("That resource is no longer in the library.")
                if (!workspace.moveToTrash(root, target.relativePath)) {
                    error("The file could not be moved to trash. Nothing was changed.")
                }
                val updated = index.resources.filter { it.id != id }
                if (!writeIndex(root, index.copy(resources = updated))) {
                    error("The file is in trash but the library index could not be saved.")
                }
                runCatching { resourceDao.delete(id) }
            }
        }
    }

    private fun ResourceEntry.toEntity() = ResourceEntity(
        id = id,
        displayName = displayName,
        relativePath = relativePath,
        subjectId = subjectId,
        addedAt = addedAt,
    )

    private fun ResourceEntity.toEntry() = ResourceEntry(
        id = id,
        displayName = displayName,
        relativePath = relativePath,
        subjectId = subjectId,
        addedAt = addedAt,
    )
}
