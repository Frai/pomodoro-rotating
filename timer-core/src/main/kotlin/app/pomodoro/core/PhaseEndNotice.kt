package app.pomodoro.core

/** What the alert says when a phase finishes. Carries no user text: it shows on the lock screen. */
data class PhaseEndNotice(
    val title: String,
    val text: String,
    val actionLabel: String,
)

/**
 * [completed] is the phase that just ran out; [next] is the state the timer
 * moved to, which waits paused until the user starts it.
 */
fun PomodoroTimer.phaseEndNotice(completed: Phase, next: TimerState): PhaseEndNotice = when (completed) {
    Phase.FOCUS -> {
        val length = durationLabel(config.durationMs(next.phase))
        val cycleDone = if (next.phase == Phase.LONG_BREAK) "Cycle complete. " else ""
        PhaseEndNotice("Focus done", "${cycleDone}Take a $length break.", "Start break")
    }
    Phase.SHORT_BREAK, Phase.LONG_BREAK ->
        PhaseEndNotice("Break over", "Ready for focus ${next.session} of ${config.sessionsPerCycle}.", "Start focus")
}

private fun durationLabel(ms: Long): String {
    val totalSeconds = ms / 1000
    return if (totalSeconds % 60 == 0L) "${totalSeconds / 60} min" else "%d:%02d".format(totalSeconds / 60, totalSeconds % 60)
}
