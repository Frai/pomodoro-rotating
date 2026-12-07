package app.pomodoro

import android.app.Application
import android.content.Context
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.pomodoro.core.Phase
import app.pomodoro.core.PomodoroTimer
import app.pomodoro.core.SnapshotCodec
import app.pomodoro.core.TimerState
import app.pomodoro.core.restore
import app.pomodoro.core.snapshot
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
 * Holds the timer state and saves it to app-private storage on every change, so
 * a running timer survives Android killing the process. The monotonic clock
 * restarts on reboot, so the save uses the wall clock (see TimerSnapshot).
 */
class TimerViewModel(application: Application) : AndroidViewModel(application) {
    private val timer = PomodoroTimer()
    private val prefs = application.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private var core: TimerState = load()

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
        val next = timer.settle(transform(core, nowMs), nowMs)
        if (next != core) {
            core = next
            save(nowMs)
        }
        _ui.value = render(nowMs)
    }

    private fun load(): TimerState {
        val snapshot = SnapshotCodec.decode(prefs.getString(KEY_STATE, null)) ?: return timer.initial()
        val nowMs = now()
        val restored = timer.restore(snapshot, nowMs, wallNow()) ?: return timer.initial()
        return timer.settle(restored, nowMs)
    }

    private fun save(nowMs: Long) {
        val text = SnapshotCodec.encode(timer.snapshot(core, nowMs, wallNow()))
        prefs.edit().putString(KEY_STATE, text).apply()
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
    private fun wallNow(): Long = System.currentTimeMillis()

    private companion object {
        const val TICK_MS = 250L
        const val PREFS_NAME = "timer"
        const val KEY_STATE = "state"
    }
}
