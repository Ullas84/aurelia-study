package com.aurelia.study.domain.model

import kotlinx.serialization.Serializable

/** Mirrors profile.json, stored inside the student-chosen workspace folder. */
@Serializable
data class ProfileConfig(
    val schemaVersion: Int = 1,
    val id: String,
    val name: String,
    val createdAt: Long = System.currentTimeMillis(),
)

/** One imported document. Paths are always relative to the workspace root. */
@Serializable
data class ResourceEntry(
    val id: String,
    val displayName: String,
    val relativePath: String,
    val type: String = "pdf",
    val subjectId: String? = null,
    val tagIds: List<String> = emptyList(),
    val addedAt: Long = System.currentTimeMillis(),
)

/** A fixed exam or deadline. Dates are stored as local start-of-day millis. */
@Serializable
data class ExamEntry(
    val id: String,
    val title: String,
    val date: Long,
    val subjectId: String? = null,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
)

/** One completed focus session. */
@Serializable
data class FocusSessionEntry(
    val id: String,
    val startedAt: Long,
    val durationMinutes: Int,
    val subjectId: String? = null,
    val completed: Boolean = true,
)

/**
 * A recorded check-in as exposed to the UI. Days without an entry are simply
 * absent from the list, so a blank day can never be mistaken for a zero score.
 */
data class CheckInRecord(
    val date: String,
    val choice: String,
    val note: String = "",
)

/** The four neutral daily check-in choices. No ranking or judgement is implied. */
object CheckInChoices {
    const val FULL = "Full"
    const val MEDIUM = "Medium"
    const val LOW = "Low"
    const val F_TIER = "F-tier"

    val all: List<String> = listOf(FULL, MEDIUM, LOW, F_TIER)
}

/**
 * Mirrors data/index.json. Kept deliberately compact so it is cheap to read
 * through a document provider; Room is the query layer built from this file.
 */
@Serializable
data class WorkspaceIndex(
    val schemaVersion: Int = 1,
    val subjects: List<String> = emptyList(),
    val tags: List<String> = emptyList(),
    val resources: List<ResourceEntry> = emptyList(),
    /** date (yyyy-MM-dd) -> one of Full, Medium, Low, F-tier. Missing days are blank. */
    val checkIns: Map<String, String> = emptyMap(),
    /** Optional note for a recorded check-in day. */
    val checkInNotes: Map<String, String> = emptyMap(),
    val exams: List<ExamEntry> = emptyList(),
    val sessions: List<FocusSessionEntry> = emptyList(),
)

/** One annotation. Coordinates are normalised 0..1 so they survive zoom changes. */
@Serializable
data class AnnotationEntry(
    val page: Int,
    val type: String,
    val points: List<Float> = emptyList(),
    val color: Long = 0L,
    val text: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
)

/** Mirrors files/<uuid>.annotations.json. */
@Serializable
data class AnnotationsFile(
    val resourceId: String,
    val annotations: List<AnnotationEntry> = emptyList(),
)
