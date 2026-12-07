package app.pomodoro

import android.content.Context
import android.os.SystemClock
import app.pomodoro.core.Phase
import app.pomodoro.core.PomodoroTimer
import app.pomodoro.core.SnapshotCodec
import app.pomodoro.core.TimerState
import app.pomodoro.core.restore
import app.pomodoro.core.snapshot
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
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

    // Set by load() when the saved timer ran out while this process did not exist.
    private var pendingCompletion: Phase? = null

    private val _state = MutableStateFlow(load())
    val state: StateFlow<TimerState> = _state.asStateFlow()

    private val _completions = MutableSharedFlow<Phase>(extraBufferCapacity = 8)

    /**
     * Emits the phase that just ran out. This fires exactly once per finished
     * phase, whether the screen's tick or the alarm notices it first, because
     * only the call that actually moves the timer on emits.
     */
    val completions: SharedFlow<Phase> = _completions.asSharedFlow()

    /** Monotonic clock: unaffected by the user changing the date or time zone. */
    fun nowMs(): Long = SystemClock.elapsedRealtime()

    fun start() = update(timer::start)
    fun toggle() = update(timer::toggle)
    fun skip() = update(timer::skip)
    fun reset() = update(timer::reset)

    /** Moves a finished phase on to the next one. Safe to call at any time. */
    fun refresh() = update { state, _ -> state }

    /**
     * If the saved timer ran out before this process started (the usual case when
     * the alarm wakes a killed app, or after a reboot), loading moved it on
     * silently. Call once, after the listeners for [completions] are in place, so
     * that phase end is still announced.
     */
    @Synchronized
    fun announceCompletionFoundOnLoad() {
        val phase = pendingCompletion ?: return
        pendingCompletion = null
        _completions.tryEmit(phase)
    }

    @Synchronized
    private fun update(transform: (TimerState, Long) -> TimerState) {
        val nowMs = nowMs()
        val changed = transform(_state.value, nowMs)
        val settled = timer.settle(changed, nowMs)
        if (settled != _state.value) {
            _state.value = settled
            save(settled, nowMs)
        }
        // settle() hands back the same object unless the phase really ran out.
        if (settled !== changed) _completions.tryEmit(changed.phase)
    }

    private fun load(): TimerState {
        val snapshot = SnapshotCodec.decode(prefs.getString(KEY_STATE, null)) ?: return timer.initial()
        val nowMs = nowMs()
        val restored = timer.restore(snapshot, nowMs, System.currentTimeMillis()) ?: return timer.initial()
        val settled = timer.settle(restored, nowMs)
        if (settled !== restored) pendingCompletion = restored.phase
        return settled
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
