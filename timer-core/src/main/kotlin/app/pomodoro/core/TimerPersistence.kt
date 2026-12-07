package app.pomodoro.core

import kotlin.math.max

/**
 * What gets written to disk. The monotonic clock restarts at every reboot, so a
 * saved snapshot uses the wall clock instead: [savedAtWallMs] is when it was
 * written, and [remainingMs] is the time left at that moment.
 */
data class TimerSnapshot(
    val phase: Phase,
    val session: Int,
    val running: Boolean,
    val remainingMs: Long,
    val savedAtWallMs: Long,
)

/**
 * Text form of a [TimerSnapshot], for SharedPreferences. Decoding is strict:
 * anything unexpected returns null, so a corrupt or tampered value falls back
 * to a fresh timer instead of crashing or producing odd state.
 */
object SnapshotCodec {
    private const val VERSION = "v1"
    private const val SEPARATOR = '|'

    fun encode(snapshot: TimerSnapshot): String = listOf(
        VERSION,
        snapshot.phase.name,
        snapshot.session,
        snapshot.running,
        snapshot.remainingMs,
        snapshot.savedAtWallMs,
    ).joinToString(SEPARATOR.toString())

    fun decode(text: String?): TimerSnapshot? {
        if (text == null || text.length > MAX_LENGTH) return null
        val parts = text.split(SEPARATOR)
        if (parts.size != 6 || parts[0] != VERSION) return null
        val phase = Phase.entries.firstOrNull { it.name == parts[1] } ?: return null
        val session = parts[2].toIntOrNull() ?: return null
        val running = when (parts[3]) {
            "true" -> true
            "false" -> false
            else -> return null
        }
        val remainingMs = parts[4].toLongOrNull() ?: return null
        val savedAtWallMs = parts[5].toLongOrNull() ?: return null
        return TimerSnapshot(phase, session, running, remainingMs, savedAtWallMs)
    }

    private const val MAX_LENGTH = 100
}

fun PomodoroTimer.snapshot(state: TimerState, nowMs: Long, wallNowMs: Long): TimerSnapshot =
    TimerSnapshot(
        phase = state.phase,
        session = state.session,
        running = state.running,
        remainingMs = remainingMs(state, nowMs),
        savedAtWallMs = wallNowMs,
    )

/**
 * Rebuilds a state from a snapshot. While the timer was running, the wall-clock
 * time that passed since saving is subtracted, so a timer left running through a
 * process kill keeps counting. Returns null if the snapshot does not fit this
 * timer's configuration (for example a session number out of range).
 *
 * If a running timer ran out while the app was away, pass the result through
 * [PomodoroTimer.settle]: it moves to the next phase and waits there.
 */
fun PomodoroTimer.restore(snapshot: TimerSnapshot, nowMs: Long, wallNowMs: Long): TimerState? {
    if (snapshot.session !in 1..config.sessionsPerCycle) return null
    if (snapshot.remainingMs !in 0..config.durationMs(snapshot.phase)) return null

    if (!snapshot.running) {
        return TimerState(snapshot.phase, snapshot.session, running = false, remainingMs = snapshot.remainingMs, startedAtMs = null)
    }
    val elapsed = max(0L, wallNowMs - snapshot.savedAtWallMs)
    return TimerState(
        phase = snapshot.phase,
        session = snapshot.session,
        running = true,
        remainingMs = max(0L, snapshot.remainingMs - elapsed),
        startedAtMs = nowMs,
    )
}
