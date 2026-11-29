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
