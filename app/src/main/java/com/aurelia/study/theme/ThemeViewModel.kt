package com.aurelia.study.theme

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class ThemeViewModel(
    private val preferences: ThemePreferences,
) : ViewModel() {

    private val _theme = MutableStateFlow(AppTheme.DEFAULT)
    val theme: StateFlow<AppTheme> = _theme.asStateFlow()

    init {
        viewModelScope.launch {
            preferences.selectedTheme.collect { stored ->
                _theme.value = stored
            }
        }
    }

    fun setTheme(theme: AppTheme) {
        _theme.value = theme
        viewModelScope.launch {
            preferences.setTheme(theme)
        }
    }
}
