package com.aurelia.study.ui.profiles

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aurelia.study.data.repository.ProfileRepository
import com.aurelia.study.data.repository.StudyProfile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ProfileViewModel(
    private val repository: ProfileRepository,
) : ViewModel() {

    val profiles = repository.profiles.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        emptyList(),
    )

    val activeProfile: StateFlow<StudyProfile?> = repository.activeProfile.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        null,
    )

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    fun connectFolder(uri: Uri, name: String) {
        viewModelScope.launch {
            repository.connectFolder(uri, name)
                .onSuccess { _message.value = "Connected ${it.name}." }
                .onFailure { _message.value = it.message ?: "Could not connect that folder." }
        }
    }

    fun select(id: String) {
        viewModelScope.launch { repository.select(id) }
    }

    fun rename(id: String, name: String) {
        viewModelScope.launch { repository.rename(id, name) }
    }

    fun remove(id: String) {
        viewModelScope.launch {
            repository.remove(id)
            _message.value = "Profile removed. Its folder files were left untouched."
        }
    }

    fun hasAccess(profile: StudyProfile): Boolean = repository.hasAccess(profile)

    fun clearMessage() {
        _message.value = null
    }
}
