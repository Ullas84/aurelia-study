package com.aurelia.study.domain

import com.aurelia.study.domain.model.CheckInChoices
import com.aurelia.study.domain.model.ExamEntry
import com.aurelia.study.domain.model.FocusSessionEntry
import com.aurelia.study.domain.model.WorkspaceIndex
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkspaceIndexTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun blankDayIsAbsentFromCheckIns() {
        val index = WorkspaceIndex()

        assertTrue(index.checkIns.isEmpty())
        assertTrue(index.checkInNotes.isEmpty())
        assertTrue(index.exams.isEmpty())
        assertTrue(index.sessions.isEmpty())
    }

    @Test
    fun indexRoundTripsThroughSidecarJson() {
        val index = WorkspaceIndex(
            exams = listOf(
                ExamEntry(
                    id = "exam-1",
                    title = "Physics paper",
                    date = 1_767_225_600_000L,
                    notes = "Chapters 1-4",
                    createdAt = 1_767_000_000_000L,
                ),
            ),
            checkIns = mapOf("2026-01-10" to CheckInChoices.LOW),
            checkInNotes = mapOf("2026-01-10" to "Tired but steady"),
            sessions = listOf(
                FocusSessionEntry(
                    id = "session-1",
                    startedAt = 1_767_225_600_000L,
                    durationMinutes = 25,
                ),
            ),
        )

        val decoded = json.decodeFromString<WorkspaceIndex>(json.encodeToString(index))

        assertEquals(index, decoded)
    }

    @Test
    fun olderIndexWithoutNewFieldsStillDecodes() {
        val legacy = """{"schemaVersion":1,"subjects":[],"tags":[],"resources":[]}"""

        val decoded = json.decodeFromString<WorkspaceIndex>(legacy)

        assertTrue(decoded.exams.isEmpty())
        assertTrue(decoded.sessions.isEmpty())
        assertTrue(decoded.checkIns.isEmpty())
    }
}
