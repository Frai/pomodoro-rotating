package app.pomodoro.core

private const val MINUTE_MS = 60_000L

/** Allowed range for each setting, in whole minutes (sessions are a plain count). */
object ConfigLimits {
    val focusMinutes = 1..120
    val shortBreakMinutes = 1..60
    val longBreakMinutes = 1..120
    val sessions = 2..8
}

val TimerConfig.focusMinutes: Int get() = (focusMs / MINUTE_MS).toInt()
val TimerConfig.shortBreakMinutes: Int get() = (shortBreakMs / MINUTE_MS).toInt()
val TimerConfig.longBreakMinutes: Int get() = (longBreakMs / MINUTE_MS).toInt()

/** Builds a config from whole minutes, or null if any value is out of range. */
fun timerConfigOfMinutes(focus: Int, shortBreak: Int, longBreak: Int, sessions: Int): TimerConfig? {
    if (focus !in ConfigLimits.focusMinutes) return null
    if (shortBreak !in ConfigLimits.shortBreakMinutes) return null
    if (longBreak !in ConfigLimits.longBreakMinutes) return null
    if (sessions !in ConfigLimits.sessions) return null
    return TimerConfig(focus * MINUTE_MS, shortBreak * MINUTE_MS, longBreak * MINUTE_MS, sessions)
}

/** True for configs the settings screen can produce: whole minutes, inside the limits. */
fun TimerConfig.isValid(): Boolean {
    val wholeMinutes = focusMs % MINUTE_MS == 0L && shortBreakMs % MINUTE_MS == 0L && longBreakMs % MINUTE_MS == 0L
    return wholeMinutes &&
        timerConfigOfMinutes(focusMinutes, shortBreakMinutes, longBreakMinutes, sessionsPerCycle) != null
}

object Presets {
    val classic: TimerConfig = TimerConfig()
    val deepWork: TimerConfig = checkNotNull(timerConfigOfMinutes(50, 10, 30, 4))
}

/** Text form for SharedPreferences. Strict: anything unexpected decodes to null. */
object ConfigCodec {
    private const val VERSION = "c1"

    fun encode(config: TimerConfig): String =
        listOf(VERSION, config.focusMinutes, config.shortBreakMinutes, config.longBreakMinutes, config.sessionsPerCycle)
            .joinToString("|")

    fun decode(text: String?): TimerConfig? {
        if (text == null || text.length > 40) return null
        val parts = text.split("|")
        if (parts.size != 5 || parts[0] != VERSION) return null
        val numbers = parts.drop(1).map { it.toIntOrNull() ?: return null }
        return timerConfigOfMinutes(numbers[0], numbers[1], numbers[2], numbers[3])
    }
}

/**
 * One tap on a stepper. [coarse] fields (focus, long break) move in fives,
 * with 1 minute kept as the lowest stop so the alert can be tested quickly:
 * 1, 5, 10, 15 ... Other fields move by one.
 */
fun nextMinutes(value: Int, up: Boolean, range: IntRange, coarse: Boolean): Int {
    val next = when {
        !coarse -> if (up) value + 1 else value - 1
        up -> if (value < 5) 5 else (value / 5 + 1) * 5
        else -> if (value <= 5) 1 else (value - 1) / 5 * 5
    }
    return next.coerceIn(range)
}

/**
 * Settings can only change while a fresh phase waits to be started, so a
 * running or half-finished phase never changes length under the user.
 */
fun PomodoroTimer.canEditConfig(state: TimerState): Boolean =
    !state.running && state.remainingMs == config.durationMs(state.phase)

/**
 * The idle state to continue from after switching to [newTimer]. Changing only
 * lengths keeps the phase and session; changing the number of sessions starts
 * a fresh cycle, because the current session number might no longer fit.
 */
fun PomodoroTimer.stateAfterConfigChange(state: TimerState, newTimer: PomodoroTimer): TimerState =
    if (newTimer.config.sessionsPerCycle != config.sessionsPerCycle) {
        newTimer.initial()
    } else {
        TimerState(state.phase, state.session, running = false, remainingMs = newTimer.config.durationMs(state.phase), startedAtMs = null)
    }
