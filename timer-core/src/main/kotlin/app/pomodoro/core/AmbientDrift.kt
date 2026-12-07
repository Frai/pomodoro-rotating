package app.pomodoro.core

/** A small shift of the whole ambient layout, in dp, so no pixel stays lit in one place for hours. */
data class Drift(val dx: Int, val dy: Int)

private val positions = listOf(
    Drift(0, 0), Drift(6, -4), Drift(-5, 6), Drift(4, 5), Drift(-6, -3),
    Drift(2, -6), Drift(-3, 3), Drift(6, 2), Drift(-4, -6), Drift(5, 6),
)

/**
 * Where the layout sits during the given wall-clock minute (minutes since the epoch).
 * Changes every minute, wanders around the origin, and repeats only every
 * [positions].size minutes. The same minute always gives the same answer.
 */
fun driftForMinute(minute: Long): Drift = positions[Math.floorMod(minute, positions.size.toLong()).toInt()]

/** Largest shift on either axis, so a layout knows how much margin to leave. */
const val MAX_DRIFT_DP = 6
