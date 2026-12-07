package app.pomodoro

import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.pomodoro.core.Phase
import app.pomodoro.core.PomodoroTimer
import app.pomodoro.core.TimerState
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
)

/**
 * Holds the timer state. State lives in memory only: if Android kills the
 * process the timer is lost. Surviving that is a later step (foreground
 * service plus an exact alarm).
 */
class TimerViewModel : ViewModel() {
    private val timer = PomodoroTimer()
    private var core: TimerState = timer.initial()

    private val _ui = MutableStateFlow(render(now()))
    val ui: StateFlow<TimerUi> = _ui.asStateFlow()

    init {
        viewModelScope.launch {
            while (isActive) {
                delay(TICK_MS)
                if (core.running) update { state, _ -> state }
            }
        }
    }

    fun onToggle() = update(timer::toggle)
    fun onSkip() = update(timer::skip)
    fun onReset() = update(timer::reset)

    private fun update(transform: (TimerState, Long) -> TimerState) {
        val nowMs = now()
        core = timer.settle(transform(core, nowMs), nowMs)
        _ui.value = render(nowMs)
    }

    private fun render(nowMs: Long): TimerUi {
        val remainingMs = timer.remainingMs(core, nowMs)
        return TimerUi(
            phase = core.phase,
            session = core.session,
            sessions = timer.config.sessionsPerCycle,
            remainingSeconds = ((remainingMs + 999) / 1000).toInt(),
            totalMinutes = (timer.config.durationMs(core.phase) / 60_000L).toInt(),
            progress = timer.progress(core, nowMs),
            running = core.running,
        )
    }

    private fun now(): Long = SystemClock.elapsedRealtime()

    private companion object {
        const val TICK_MS = 250L
    }
}
