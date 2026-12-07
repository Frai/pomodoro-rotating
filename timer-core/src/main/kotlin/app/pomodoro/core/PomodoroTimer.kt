package app.pomodoro.core

import kotlin.math.max
import kotlin.math.min

enum class Phase { FOCUS, SHORT_BREAK, LONG_BREAK }

data class TimerConfig(
    val focusMs: Long = 25 * 60_000L,
    val shortBreakMs: Long = 5 * 60_000L,
    val longBreakMs: Long = 15 * 60_000L,
    val sessionsPerCycle: Int = 4,
) {
    fun durationMs(phase: Phase): Long = when (phase) {
        Phase.FOCUS -> focusMs
        Phase.SHORT_BREAK -> shortBreakMs
        Phase.LONG_BREAK -> longBreakMs
    }
}

/**
 * Immutable timer state. Time is never counted by ticking: while running, the
 * remaining time is derived from [startedAtMs] on a monotonic clock, so it stays
 * correct when the app is in the background or the process is paused.
 *
 * [remainingMs] is the time left at the moment of the last start/pause.
 */
data class TimerState(
    val phase: Phase,
    val session: Int,
    val running: Boolean,
    val remainingMs: Long,
    val startedAtMs: Long?,
)

/** Pure state transitions. The caller supplies the current monotonic time. */
class PomodoroTimer(val config: TimerConfig = TimerConfig()) {

    fun initial(): TimerState =
        TimerState(Phase.FOCUS, session = 1, running = false, remainingMs = config.focusMs, startedAtMs = null)

    fun remainingMs(state: TimerState, nowMs: Long): Long {
        val started = state.startedAtMs ?: return state.remainingMs
        val elapsed = max(0L, nowMs - started)
        return max(0L, state.remainingMs - elapsed)
    }

    /** Fraction of the current phase that has elapsed, 0f..1f. */
    fun progress(state: TimerState, nowMs: Long): Float {
        val total = config.durationMs(state.phase)
        val done = total - min(total, remainingMs(state, nowMs))
        return (done.toDouble() / total).toFloat()
    }

    fun start(state: TimerState, nowMs: Long): TimerState =
        if (state.running) state else state.copy(running = true, startedAtMs = nowMs)

    fun pause(state: TimerState, nowMs: Long): TimerState =
        if (!state.running) state
        else state.copy(running = false, remainingMs = remainingMs(state, nowMs), startedAtMs = null)

    fun toggle(state: TimerState, nowMs: Long): TimerState =
        if (state.running) pause(state, nowMs) else start(state, nowMs)

    /** Restart the current phase from its full length, keeping the running/paused status. */
    fun reset(state: TimerState, nowMs: Long): TimerState = state.copy(
        remainingMs = config.durationMs(state.phase),
        startedAtMs = if (state.running) nowMs else null,
    )

    /** Jump to the next phase, keeping the running/paused status. */
    fun skip(state: TimerState, nowMs: Long): TimerState {
        val next = nextPhase(state)
        return if (state.running) next.copy(running = true, startedAtMs = nowMs) else next
    }

    /**
     * Call regularly. If a running phase has run out, moves to the next phase
     * and waits there, paused, until the user starts it.
     */
    fun settle(state: TimerState, nowMs: Long): TimerState =
        if (state.running && remainingMs(state, nowMs) == 0L) nextPhase(state) else state

    private fun nextPhase(state: TimerState): TimerState = when (state.phase) {
        Phase.FOCUS -> {
            val phase = if (state.session >= config.sessionsPerCycle) Phase.LONG_BREAK else Phase.SHORT_BREAK
            TimerState(phase, state.session, running = false, remainingMs = config.durationMs(phase), startedAtMs = null)
        }
        Phase.SHORT_BREAK ->
            TimerState(Phase.FOCUS, state.session + 1, running = false, remainingMs = config.focusMs, startedAtMs = null)
        Phase.LONG_BREAK ->
            TimerState(Phase.FOCUS, session = 1, running = false, remainingMs = config.focusMs, startedAtMs = null)
    }
}
