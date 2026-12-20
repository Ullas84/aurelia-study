package com.aurelia.study.data.repository

import android.content.Context
import android.net.Uri
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.aurelia.study.data.workspace.WorkspaceManager
import com.aurelia.study.domain.model.ProfileConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

private val Context.profileDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "aurelia_profiles",
)

/** A connected workspace, as recorded in the app's disposable registry. */
@Serializable
data class StudyProfile(
    val id: String,
    val name: String,
    val folderUri: String,
    val createdAt: Long = System.currentTimeMillis(),
    /** Changes on every folder connect/reconnect so observers can reload the workspace. */
    val lastConnectedAt: Long = 0L,
)

/**
 * Owns the profile registry and the connection between a profile and a
 * student-chosen folder. Removing a profile never deletes folder contents.
 */
class ProfileRepository(
    private val context: Context,
    private val workspace: WorkspaceManager,
) {

    private val json = Json { ignoreUnknownKeys = true }
    private val profilesKey = stringPreferencesKey("profiles")
    private val activeKey = stringPreferencesKey("active_profile_id")

    val profiles: Flow<List<StudyProfile>> = context.profileDataStore.data.map { preferences ->
        decodeList(preferences[profilesKey])
    }

    val activeProfile: Flow<StudyProfile?> = combine(
        profiles,
        context.profileDataStore.data.map { it[activeKey] },
    ) { all, activeId ->
        all.firstOrNull { it.id == activeId } ?: all.firstOrNull()
    }

    private fun decodeList(raw: String?): List<StudyProfile> =
        if (raw.isNullOrBlank()) {
            emptyList()
        } else {
            runCatching { json.decodeFromString<List<StudyProfile>>(raw) }
                .getOrDefault(emptyList())
        }

    fun hasAccess(profile: StudyProfile): Boolean =
        workspace.hasPermission(Uri.parse(profile.folderUri))

    /**
     * Connects a folder to a profile. If the folder already contains a
     * profile.json (for example after reinstalling), its identity is reused.
     */
    suspend fun connectFolder(uri: Uri, requestedName: String): Result<StudyProfile> =
        runCatching {
            if (!workspace.persistPermission(uri)) {
                error("Aurelia could not keep access to that folder.")
            }

            val root = workspace.root(uri) ?: error("That folder could not be opened.")
            if (!workspace.ensureStructure(root)) {
                error("Aurelia could not prepare that folder.")
            }

            val existing = workspace.readText(root, WorkspaceManager.PROFILE_PATH)
                ?.let { runCatching { json.decodeFromString<ProfileConfig>(it) }.getOrNull() }

            val profile = StudyProfile(
                id = existing?.id ?: UUID.randomUUID().toString(),
                name = requestedName.ifBlank { existing?.name ?: root.name ?: "Study" },
                folderUri = uri.toString(),
                createdAt = existing?.createdAt ?: System.currentTimeMillis(),
                lastConnectedAt = System.currentTimeMillis(),
            )

            val config = existing?.copy(name = profile.name)
                ?: ProfileConfig(
                    id = profile.id,
                    name = profile.name,
                    createdAt = profile.createdAt,
                )

            if (!workspace.writeText(
                    root,
                    WorkspaceManager.PROFILE_PATH,
                    json.encodeToString(config),
                )
            ) {
                error("Could not save the profile file in that folder.")
            }

            context.profileDataStore.edit { preferences ->
                val current = decodeList(preferences[profilesKey]).toMutableList()
                current.removeAll { it.id == profile.id }
                current.add(profile)
                preferences[profilesKey] = json.encodeToString(current.toList())
                if (preferences[activeKey] == null) {
                    preferences[activeKey] = profile.id
                }
            }

            profile
        }

    suspend fun rename(id: String, name: String) {
        if (name.isBlank()) return
        val target = decodeList(readRaw()).firstOrNull { it.id == id } ?: return

        target.folderUri.let { uriString ->
            runCatching { Uri.parse(uriString) }.getOrNull()?.let { uri ->
                workspace.root(uri)?.let { root ->
                    val raw = workspace.readText(root, WorkspaceManager.PROFILE_PATH)
                    val config = raw?.let {
                        runCatching { json.decodeFromString<ProfileConfig>(it) }.getOrNull()
                    }
                    if (config != null) {
                        workspace.writeText(
                            root,
                            WorkspaceManager.PROFILE_PATH,
                            json.encodeToString(config.copy(name = name.trim())),
                        )
                    }
                }
            }
        }

        context.profileDataStore.edit { preferences ->
            val updated = decodeList(preferences[profilesKey]).map {
                if (it.id == id) it.copy(name = name.trim()) else it
            }
            preferences[profilesKey] = json.encodeToString(updated)
        }
    }

    suspend fun remove(id: String) {
        context.profileDataStore.edit { preferences ->
            val remaining = decodeList(preferences[profilesKey]).filter { it.id != id }
            preferences[profilesKey] = json.encodeToString(remaining)
            if (preferences[activeKey] == id) {
                val nextId = remaining.firstOrNull()?.id
                if (nextId == null) {
                    preferences.remove(activeKey)
                } else {
                    preferences[activeKey] = nextId
                }
            }
        }
    }

    suspend fun select(id: String) {
        context.profileDataStore.edit { preferences ->
            preferences[activeKey] = id
        }
    }

    private suspend fun readRaw(): String? =
        context.profileDataStore.data.map { it[profilesKey] }.first()
}
