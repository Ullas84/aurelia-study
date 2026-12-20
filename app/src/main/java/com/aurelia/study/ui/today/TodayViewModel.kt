package com.aurelia.study.ui.today

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aurelia.study.data.repository.ProfileRepository
import com.aurelia.study.data.repository.StudyRepository
import com.aurelia.study.domain.logic.NextAction
import com.aurelia.study.domain.logic.TodayLogic
import com.aurelia.study.domain.logic.UpcomingDeadline
import com.aurelia.study.domain.model.CheckInRecord
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

private const val DEFAULT_FOCUS_MINUTES = 25

data class FocusTimerState(
    val presetMinutes: Int = DEFAULT_FOCUS_MINUTES,
    val totalMillis: Long = DEFAULT_FOCUS_MINUTES * 60_000L,
    val remainingMillis: Long = DEFAULT_FOCUS_MINUTES * 60_000L,
    val isRunning: Boolean = false,
) {
    val progress: Float
        get() = if (totalMillis <= 0L) {
            0f
        } else {
            (remainingMillis.toFloat() / totalMillis).coerceIn(0f, 1f)
        }

    val isPaused: Boolean
        get() = !isRunning && remainingMillis > 0L && remainingMillis < totalMillis

    companion object {
        val PRESETS = listOf(15, 25, 50)
    }
}

data class TodayUiState(
    val isLoading: Boolean = true,
    val hasProfile: Boolean = false,
    val hasFolderAccess: Boolean = false,
    val profileName: String = "",
    val todayKey: String = "",
    val todayLabel: String = "",
    val nearest: UpcomingDeadline? = null,
    val upcoming: List<UpcomingDeadline> = emptyList(),
    val nextAction: NextAction? = null,
    val checkIn: CheckInRecord? = null,
    val focusedMinutesToday: Int = 0,
    val timer: FocusTimerState = FocusTimerState(),
)

class TodayViewModel(
    private val repository: StudyRepository,
    private val profiles: ProfileRepository,
) : ViewModel() {

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    private val _timer = MutableStateFlow(FocusTimerState())
    private var timerJob: Job? = null
    private var timerEndAt: Long = 0L
    private var sessionStartAt: Long = 0L

    private val clock: Flow<Long> = flow {
        while (true) {
            emit(System.currentTimeMillis())
            delay(30_000L)
        }
    }

    private val baseState: Flow<TodayUiState> = combine(
        profiles.activeProfile,
        repository.exams,
        repository.sessions,
        repository.checkIns,
        clock,
    ) { profile, exams, sessions, checkIns, now ->
        val todayKey = TodayLogic.dateKey(now)
        val upcoming = TodayLogic.upcomingDeadlines(exams, now, limit = 5)
        TodayUiState(
            isLoading = false,
            hasProfile = profile != null,
            hasFolderAccess = profile?.let { profiles.hasAccess(it) } ?: false,
            profileName = profile?.name.orEmpty(),
            todayKey = todayKey,
            todayLabel = TodayLogic.dateLabel(now),
            nearest = upcoming.firstOrNull(),
            upcoming = upcoming,
            nextAction = TodayLogic.nextAction(exams, now),
            checkIn = checkIns.firstOrNull { it.date == todayKey },
            focusedMinutesToday = TodayLogic.focusedMinutesOn(sessions, todayKey),
        )
    }

    val uiState: StateFlow<TodayUiState> = combine(baseState, _timer) { base, timer ->
        base.copy(timer = timer)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        TodayUiState(),
    )

    init {
        viewModelScope.launch {
            profiles.activeProfile
                .map { it?.let { profile -> profile.id to profile.lastConnectedAt } }
                .distinctUntilChanged()
                .collect { repository.refresh() }
        }
    }

    fun refresh() {
        viewModelScope.launch { repository.refresh() }
    }

    fun setTodayCheckIn(choice: String, note: String) {
        val todayKey = TodayLogic.dateKey(System.currentTimeMillis())
        viewModelScope.launch {
            repository.setCheckIn(todayKey, choice, note)
                .onSuccess { _message.value = "Check-in saved for today." }
                .onFailure { _message.value = it.message ?: "Could not save today's check-in." }
        }
    }

    fun clearTodayCheckIn() {
        val todayKey = TodayLogic.dateKey(System.currentTimeMillis())
        viewModelScope.launch {
            repository.clearCheckIn(todayKey)
                .onSuccess { _message.value = "Today's check-in was cleared. The day is blank again." }
                .onFailure { _message.value = it.message ?: "Could not clear today's check-in." }
        }
    }

    fun startTimer() {
        val current = _timer.value
        if (current.isRunning) return

        val remaining = if (current.remainingMillis <= 0L) current.totalMillis else current.remainingMillis
        val now = System.currentTimeMillis()
        if (remaining == current.totalMillis) {
            sessionStartAt = now
        }
        timerEndAt = now + remaining
        _timer.update { it.copy(remainingMillis = remaining, isRunning = true) }

        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (isActive) {
                val left = (timerEndAt - System.currentTimeMillis()).coerceAtLeast(0L)
                _timer.update { it.copy(remainingMillis = left, isRunning = left > 0L) }
                if (left <= 0L) {
                    finishTimer()
                    break
                }
                delay(200L)
            }
        }
    }

    fun pauseTimer() {
        val state = _timer.value
        if (!state.isRunning) return

        timerJob?.cancel()
        timerJob = null
        val left = (timerEndAt - System.currentTimeMillis()).coerceAtLeast(0L)
        timerEndAt = 0L
        if (left <= 0L) {
            _timer.update { it.copy(remainingMillis = 0L, isRunning = false) }
            finishTimer()
        } else {
            _timer.update { it.copy(remainingMillis = left, isRunning = false) }
        }
    }

    fun resetTimer() {
        timerJob?.cancel()
        timerJob = null
        timerEndAt = 0L
        sessionStartAt = 0L
        _timer.update { it.copy(remainingMillis = it.totalMillis, isRunning = false) }
    }

    fun selectPreset(minutes: Int) {
        if (minutes <= 0 || _timer.value.isRunning) return
        sessionStartAt = 0L
        val total = minutes * 60_000L
        _timer.value = FocusTimerState(
            presetMinutes = minutes,
            totalMillis = total,
            remainingMillis = total,
        )
    }

    private fun finishTimer() {
        timerJob = null
        timerEndAt = 0L
        val state = _timer.value
        val startedAt = if (sessionStartAt > 0L) {
            sessionStartAt
        } else {
            System.currentTimeMillis() - state.totalMillis
        }
        sessionStartAt = 0L
        _timer.update { it.copy(isRunning = false, remainingMillis = it.totalMillis) }

        viewModelScope.launch {
            repository.logSession(
                startedAt = startedAt,
                durationMinutes = state.presetMinutes,
            ).onSuccess {
                _message.value = "Logged ${state.presetMinutes} min of focus."
            }.onFailure {
                _message.value = it.message ?: "The timer finished, but the session could not be saved."
            }
        }
    }

    fun clearMessage() {
        _message.value = null
    }
}
