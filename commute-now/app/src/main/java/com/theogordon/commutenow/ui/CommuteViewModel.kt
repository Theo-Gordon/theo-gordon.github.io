package com.theogordon.commutenow.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.theogordon.commutenow.data.CommuteRepository
import com.theogordon.commutenow.data.model.CommuteBoard
import com.theogordon.commutenow.data.model.Direction
import com.theogordon.commutenow.data.settings.SettingsStore
import com.theogordon.commutenow.di.ServiceLocator
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalTime

@OptIn(ExperimentalCoroutinesApi::class)
class CommuteViewModel(
    private val repository: CommuteRepository,
    private val settingsStore: SettingsStore,
    private val now: () -> Instant = Instant::now,
    private val localTime: () -> LocalTime = LocalTime::now,
) : ViewModel() {

    private val _direction = MutableStateFlow(Direction.TO_WORK)
    val direction: StateFlow<Direction> = _direction.asStateFlow()

    /** Bumped to force a re-fetch without changing direction. */
    private val refreshToken = MutableStateFlow(0)

    /**
     * Ticks so the "in 4 min" countdowns stay honest without re-fetching anything. Five seconds
     * is under half a minute-boundary, so a displayed minute is never more than ~5s stale.
     */
    val clock: StateFlow<Instant> = flow {
        while (true) {
            emit(now())
            delay(CLOCK_TICK_MS)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), now())

    val board: StateFlow<CommuteBoard?> =
        combine(_direction, refreshToken) { direction, _ -> direction }
            .flatMapLatest { repository.board(it) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    init {
        // Pick the likely direction once, from the time of day, before anything renders. Guessing
        // wrong costs one tap; making you choose every morning costs one tap every morning.
        viewModelScope.launch {
            val settings = settingsStore.settings.first()
            _direction.value =
                if (localTime().isBefore(settings.morningEndsAt)) Direction.TO_WORK else Direction.TO_HOME
        }
    }

    fun toggleDirection() {
        _direction.value =
            if (_direction.value == Direction.TO_WORK) Direction.TO_HOME else Direction.TO_WORK
    }

    fun refresh() {
        refreshToken.value += 1
    }

    companion object {
        private const val CLOCK_TICK_MS = 5_000L

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                CommuteViewModel(ServiceLocator.repository, ServiceLocator.settingsStore)
            }
        }
    }
}
