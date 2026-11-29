package com.aurelia.study.ui.library

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aurelia.study.data.repository.ProfileRepository
import com.aurelia.study.data.repository.ResourceRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class LibraryViewModel(
    private val repository: ResourceRepository,
    profiles: ProfileRepository,
) : ViewModel() {

    val entries = repository.resources.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        emptyList(),
    )

    val activeProfile = profiles.activeProfile.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        null,
    )

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    fun refresh() {
        viewModelScope.launch { repository.refresh() }
    }

    fun import(uri: Uri, name: String) {
        viewModelScope.launch {
            repository.importDocument(uri, name)
                .onSuccess { _message.value = "Imported ${it.displayName}." }
                .onFailure { _message.value = it.message ?: "Could not import that document." }
        }
    }

    fun rename(id: String, name: String) {
        viewModelScope.launch {
            repository.renameResource(id, name)
            _message.value = "Resource renamed."
        }
    }

    fun trash(id: String) {
        viewModelScope.launch {
            repository.trashResource(id)
                .onSuccess { _message.value = "Moved to trash. You can recover it from the folder." }
                .onFailure { _message.value = it.message ?: "Could not move that file to trash." }
        }
    }

    fun clearMessage() {
        _message.value = null
    }
}
