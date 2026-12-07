package app.pomodoro.core

/**
 * What the lock-screen notification should say while a phase is in progress.
 *
 * [countdownMs] is set while the timer runs: the system draws and updates the
 * countdown itself, so it stays right even if the app process is killed. It is
 * null while paused, when the text carries the frozen time instead.
 */
data class OngoingNotice(
    val title: String,
    val text: String,
    val countdownMs: Long?,
)

fun Phase.title(): String = when (this) {
    Phase.FOCUS -> "Focus"
    Phase.SHORT_BREAK -> "Short break"
    Phase.LONG_BREAK -> "Long break"
}

/**
 * Returns null when there is nothing in progress: a fresh phase that has not
 * been started yet (for example right after one finished) needs no ongoing
 * notification.
 *
 * Deliberately carries no user text: it shows on the lock screen.
 */
fun PomodoroTimer.ongoingNotice(state: TimerState, nowMs: Long): OngoingNotice? {
    val remaining = remainingMs(state, nowMs)
    val sessionText = "Session ${state.session} of ${config.sessionsPerCycle}"

    if (state.running) {
        return OngoingNotice(state.phase.title(), sessionText, countdownMs = remaining)
    }
    if (remaining >= config.durationMs(state.phase)) return null

    val totalSeconds = (remaining + 999) / 1000
    val clock = "%d:%02d".format(totalSeconds / 60, totalSeconds % 60)
    return OngoingNotice("${state.phase.title()} paused", "$clock left · $sessionText", countdownMs = null)
}
