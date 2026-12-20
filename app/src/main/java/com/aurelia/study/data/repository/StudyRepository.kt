package com.aurelia.study.data.repository

import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import com.aurelia.study.data.cache.CheckInDao
import com.aurelia.study.data.cache.CheckInEntity
import com.aurelia.study.data.cache.ExamDao
import com.aurelia.study.data.cache.ExamEntity
import com.aurelia.study.data.cache.FocusSessionDao
import com.aurelia.study.data.cache.FocusSessionEntity
import com.aurelia.study.data.workspace.WorkspaceIndexLock
import com.aurelia.study.data.workspace.WorkspaceManager
import com.aurelia.study.domain.logic.TodayLogic
import com.aurelia.study.domain.model.CheckInChoices
import com.aurelia.study.domain.model.CheckInRecord
import com.aurelia.study.domain.model.ExamEntry
import com.aurelia.study.domain.model.FocusSessionEntry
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
 * Stores deadlines, check-ins and focus sessions in data/index.json and mirrors
 * them into the Room cache. Every write reads the whole index under a shared
 * lock, changes only its own section, and writes it back atomically.
 */
class StudyRepository(
    private val workspace: WorkspaceManager,
    private val profiles: ProfileRepository,
    private val examDao: ExamDao,
    private val sessionDao: FocusSessionDao,
    private val checkInDao: CheckInDao,
) {

    private val json = Json { ignoreUnknownKeys = true }

    val exams: Flow<List<ExamEntry>> = examDao.observeAll().map { entities ->
        entities.map { it.toEntry() }
    }

    val sessions: Flow<List<FocusSessionEntry>> = sessionDao.observeAll().map { entities ->
        entities.map { it.toEntry() }
    }

    val checkIns: Flow<List<CheckInRecord>> = checkInDao.observeAll().map { entities ->
        entities.map { CheckInRecord(date = it.date, choice = it.choice, note = it.note) }
    }

    private suspend fun activeRoot(): DocumentFile? =
        profiles.activeProfile.first()
            ?.let { Uri.parse(it.folderUri) }
            ?.let { workspace.root(it) }

    private fun readIndex(root: DocumentFile): WorkspaceIndex =
        workspace.readText(root, WorkspaceManager.INDEX_PATH)
            ?.let { runCatching { json.decodeFromString<WorkspaceIndex>(it) }.getOrNull() }
            ?: WorkspaceIndex()

    private fun writeIndex(root: DocumentFile, index: WorkspaceIndex): Boolean =
        workspace.writeText(root, WorkspaceManager.INDEX_PATH, json.encodeToString(index))

    private suspend fun mutateIndex(
        transform: (WorkspaceIndex) -> WorkspaceIndex,
    ): Result<WorkspaceIndex> = withContext(Dispatchers.IO) {
        WorkspaceIndexLock.mutex.withLock {
            runCatching {
                val root = activeRoot() ?: error("Connect a profile folder first.")
                val updated = transform(readIndex(root))
                if (!writeIndex(root, updated)) {
                    error("Could not save data/index.json in your folder.")
                }
                updated
            }
        }
    }

    /** The sidecar is already saved; a cache write failure must not report a lost save. */
    private suspend fun syncCache(block: suspend () -> Unit) {
        try {
            block()
        } catch (_: Exception) {
            // Room is rebuildable from index.json on the next refresh.
        }
    }

    /** Rebuilds the Room cache from the workspace sidecar. */
    suspend fun refresh() {
        withContext(Dispatchers.IO) {
            runCatching {
                WorkspaceIndexLock.mutex.withLock {
                    val root = activeRoot() ?: return@withLock
                    val index = readIndex(root)

                    val exams = index.exams.map { it.toEntity() }
                    examDao.clear()
                    if (exams.isNotEmpty()) examDao.upsertAll(exams)

                    val sessions = index.sessions.map { it.toEntity() }
                    sessionDao.clear()
                    if (sessions.isNotEmpty()) sessionDao.upsertAll(sessions)

                    val checkIns = index.checkIns.mapNotNull { (day, choice) ->
                        if (choice in CheckInChoices.all) {
                            CheckInEntity(
                                date = day,
                                choice = choice,
                                note = index.checkInNotes[day].orEmpty(),
                            )
                        } else {
                            null
                        }
                    }
                    checkInDao.clear()
                    if (checkIns.isNotEmpty()) checkInDao.upsertAll(checkIns)
                }
            }
        }
    }

    suspend fun addExam(
        title: String,
        date: Long,
        subjectId: String? = null,
        notes: String = "",
    ): Result<ExamEntry> {
        val cleanTitle = title.trim()
        if (cleanTitle.isBlank()) {
            return Result.failure(IllegalArgumentException("Give the deadline a title."))
        }
        val entry = ExamEntry(
            id = UUID.randomUUID().toString(),
            title = cleanTitle,
            date = TodayLogic.startOfDay(date),
            subjectId = subjectId?.trim()?.takeIf { it.isNotBlank() },
            notes = notes.trim(),
        )

        val result = mutateIndex { index ->
            index.copy(exams = index.exams + entry)
        }
        if (result.isFailure) {
            return Result.failure(result.exceptionOrNull() ?: IllegalStateException("Could not save the deadline."))
        }
        syncCache { examDao.upsert(entry.toEntity()) }
        return Result.success(entry)
    }

    suspend fun updateExam(
        id: String,
        title: String,
        date: Long,
        subjectId: String? = null,
        notes: String = "",
    ): Result<ExamEntry> {
        val cleanTitle = title.trim()
        if (cleanTitle.isBlank()) {
            return Result.failure(IllegalArgumentException("Give the deadline a title."))
        }
        var updated: ExamEntry? = null
        val result = mutateIndex { index ->
            val existing = index.exams.firstOrNull { it.id == id }
                ?: error("That deadline no longer exists.")
            val changed = existing.copy(
                title = cleanTitle,
                date = TodayLogic.startOfDay(date),
                subjectId = subjectId?.trim()?.takeIf { it.isNotBlank() },
                notes = notes.trim(),
            )
            updated = changed
            index.copy(exams = index.exams.map { if (it.id == id) changed else it })
        }
        if (result.isFailure) {
            return Result.failure(result.exceptionOrNull() ?: IllegalStateException("Could not save the deadline."))
        }
        val entry = updated
            ?: return Result.failure(IllegalStateException("Could not save the deadline."))
        syncCache { examDao.upsert(entry.toEntity()) }
        return Result.success(entry)
    }

    suspend fun deleteExam(id: String): Result<Unit> {
        val result = mutateIndex { index ->
            index.copy(exams = index.exams.filterNot { it.id == id })
        }
        if (result.isFailure) {
            return Result.failure(result.exceptionOrNull() ?: IllegalStateException("Could not delete the deadline."))
        }
        syncCache { examDao.delete(id) }
        return Result.success(Unit)
    }

    /** Records one of the four check-in choices for a day, with an optional note. */
    suspend fun setCheckIn(day: String, choice: String, note: String = ""): Result<Unit> {
        if (!TodayLogic.isValidCheckIn(choice)) {
            return Result.failure(IllegalArgumentException("Choose one of the four check-in options."))
        }
        val cleanNote = TodayLogic.normalizeCheckInNote(note)
        val result = mutateIndex { index ->
            val notes = if (cleanNote.isBlank()) {
                index.checkInNotes - day
            } else {
                index.checkInNotes + (day to cleanNote)
            }
            index.copy(
                checkIns = index.checkIns + (day to choice),
                checkInNotes = notes,
            )
        }
        if (result.isFailure) {
            return Result.failure(result.exceptionOrNull() ?: IllegalStateException("Could not save the check-in."))
        }
        syncCache { checkInDao.upsert(CheckInEntity(date = day, choice = choice, note = cleanNote)) }
        return Result.success(Unit)
    }

    /** Returns a day to blank by removing its check-in completely. */
    suspend fun clearCheckIn(day: String): Result<Unit> {
        val result = mutateIndex { index ->
            index.copy(
                checkIns = index.checkIns - day,
                checkInNotes = index.checkInNotes - day,
            )
        }
        if (result.isFailure) {
            return Result.failure(result.exceptionOrNull() ?: IllegalStateException("Could not clear the check-in."))
        }
        syncCache { checkInDao.delete(day) }
        return Result.success(Unit)
    }

    suspend fun logSession(
        startedAt: Long,
        durationMinutes: Int,
        subjectId: String? = null,
    ): Result<FocusSessionEntry> {
        if (durationMinutes <= 0) {
            return Result.failure(IllegalArgumentException("A focus session needs a positive duration."))
        }
        val entry = FocusSessionEntry(
            id = UUID.randomUUID().toString(),
            startedAt = startedAt,
            durationMinutes = durationMinutes,
            subjectId = subjectId?.trim()?.takeIf { it.isNotBlank() },
            completed = true,
        )
        val result = mutateIndex { index ->
            index.copy(sessions = index.sessions + entry)
        }
        if (result.isFailure) {
            return Result.failure(result.exceptionOrNull() ?: IllegalStateException("Could not save the focus session."))
        }
        syncCache { sessionDao.upsert(entry.toEntity()) }
        return Result.success(entry)
    }

    private fun ExamEntry.toEntity() = ExamEntity(
        id = id,
        title = title,
        date = date,
        subjectId = subjectId,
        notes = notes,
        createdAt = createdAt,
    )

    private fun ExamEntity.toEntry() = ExamEntry(
        id = id,
        title = title,
        date = date,
        subjectId = subjectId,
        notes = notes,
        createdAt = createdAt,
    )

    private fun FocusSessionEntry.toEntity() = FocusSessionEntity(
        id = id,
        startedAt = startedAt,
        durationMinutes = durationMinutes,
        subjectId = subjectId,
        completed = completed,
    )

    private fun FocusSessionEntity.toEntry() = FocusSessionEntry(
        id = id,
        startedAt = startedAt,
        durationMinutes = durationMinutes,
        subjectId = subjectId,
        completed = completed,
    )
}
