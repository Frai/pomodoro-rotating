package app.pomodoro

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.pomodoro.core.Phase
import app.pomodoro.core.TimerConfig
import app.pomodoro.core.canEditConfig
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class TimerUi(
    val phase: Phase,
    val session: Int,
    val sessions: Int,
    val remainingSeconds: Int,
    val totalMinutes: Int,
    val progress: Float,
    val running: Boolean,
    val config: TimerConfig,
    /** True while a fresh phase waits to be started: the only time settings may change. */
    val canEditSettings: Boolean,
    /** Go to the ambient screen after a while without a touch while the timer runs. */
    val autoAmbient: Boolean,
)

/**
 * Turns the shared timer state into what the screen shows, re-rendering four
 * times a second so the ring and digits stay smooth. It owns no timer state.
 */
class TimerViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = (application as PomodoroApp).repository
    private val settings = (application as PomodoroApp).settings

    private val _ui = MutableStateFlow(render())
    val ui: StateFlow<TimerUi> = _ui.asStateFlow()

    init {
        viewModelScope.launch {
            while (isActive) {
                delay(TICK_MS)
                repository.refresh()
                _ui.value = render()
            }
        }
    }

    fun onToggle() = act(repository::toggle)
    fun onSkip() = act(repository::skip)
    fun onReset() = act(repository::reset)
    fun onConfigChange(config: TimerConfig) = act { repository.updateConfig(config) }
    fun onAutoAmbientChange(enabled: Boolean) = act { settings.setAutoAmbient(enabled) }

    private fun act(change: () -> Unit) {
        change()
        _ui.value = render()
    }

    private fun render(): TimerUi {
        val timer = repository.timer
        val state = repository.state.value
        val nowMs = repository.nowMs()
        val remainingMs = timer.remainingMs(state, nowMs)
        return TimerUi(
            phase = state.phase,
            session = state.session,
            sessions = timer.config.sessionsPerCycle,
            remainingSeconds = ((remainingMs + 999) / 1000).toInt(),
            totalMinutes = (timer.config.durationMs(state.phase) / 60_000L).toInt(),
            progress = timer.progress(state, nowMs),
            running = state.running,
            config = timer.config,
            canEditSettings = timer.canEditConfig(state),
            autoAmbient = settings.autoAmbient.value,
        )
    }

    private companion object {
        const val TICK_MS = 250L
    }
}
