package com.aurelia.study.ui.deadlines

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aurelia.study.data.repository.ProfileRepository
import com.aurelia.study.data.repository.StudyRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class DeadlinesViewModel(
    private val repository: StudyRepository,
    private val profiles: ProfileRepository,
) : ViewModel() {

    val exams = repository.exams.stateIn(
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

    init {
        viewModelScope.launch {
            profiles.activeProfile
                .map { it?.let { profile -> profile.id to profile.lastConnectedAt } }
                .distinctUntilChanged()
                .collect { repository.refresh() }
        }
    }

    fun add(title: String, dateMillis: Long, notes: String) {
        viewModelScope.launch {
            repository.addExam(title = title, date = dateMillis, notes = notes)
                .onSuccess { _message.value = "Deadline saved." }
                .onFailure { _message.value = it.message ?: "Could not save the deadline." }
        }
    }

    fun update(id: String, title: String, dateMillis: Long, notes: String) {
        viewModelScope.launch {
            repository.updateExam(id = id, title = title, date = dateMillis, notes = notes)
                .onSuccess { _message.value = "Deadline updated." }
                .onFailure { _message.value = it.message ?: "Could not update the deadline." }
        }
    }

    fun delete(id: String) {
        viewModelScope.launch {
            repository.deleteExam(id)
                .onSuccess { _message.value = "Deadline deleted." }
                .onFailure { _message.value = it.message ?: "Could not delete the deadline." }
        }
    }

    fun clearMessage() {
        _message.value = null
    }
}
