package app.pomodoro

import android.content.Context
import android.os.SystemClock
import app.pomodoro.core.PomodoroTimer
import app.pomodoro.core.SnapshotCodec
import app.pomodoro.core.TimerState
import app.pomodoro.core.restore
import app.pomodoro.core.snapshot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The one place the timer state lives. There is a single instance per process
 * (see [PomodoroApp]), shared by the screen's ViewModel and, later, by
 * notification buttons and alarms that run while no screen exists.
 *
 * Every change is saved to app-private storage, so the state also survives the
 * process being killed. The monotonic clock restarts at reboot, so the save uses
 * the wall clock (see TimerSnapshot).
 *
 * All changes happen on the main thread (screen, broadcast receivers), and the
 * mutators are synchronized as a precaution.
 */
class TimerRepository(context: Context, val timer: PomodoroTimer = PomodoroTimer()) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _state = MutableStateFlow(load())
    val state: StateFlow<TimerState> = _state.asStateFlow()

    /** Monotonic clock: unaffected by the user changing the date or time zone. */
    fun nowMs(): Long = SystemClock.elapsedRealtime()

    fun toggle() = update(timer::toggle)
    fun skip() = update(timer::skip)
    fun reset() = update(timer::reset)

    /** Moves a finished phase on to the next one. Safe to call at any time. */
    fun refresh() = update { state, _ -> state }

    @Synchronized
    private fun update(transform: (TimerState, Long) -> TimerState) {
        val nowMs = nowMs()
        val next = timer.settle(transform(_state.value, nowMs), nowMs)
        if (next != _state.value) {
            _state.value = next
            save(next, nowMs)
        }
    }

    private fun load(): TimerState {
        val snapshot = SnapshotCodec.decode(prefs.getString(KEY_STATE, null)) ?: return timer.initial()
        val nowMs = nowMs()
        val restored = timer.restore(snapshot, nowMs, System.currentTimeMillis()) ?: return timer.initial()
        return timer.settle(restored, nowMs)
    }

    private fun save(state: TimerState, nowMs: Long) {
        val text = SnapshotCodec.encode(timer.snapshot(state, nowMs, System.currentTimeMillis()))
        prefs.edit().putString(KEY_STATE, text).apply()
    }

    private companion object {
        const val PREFS_NAME = "timer"
        const val KEY_STATE = "state"
    }
}
