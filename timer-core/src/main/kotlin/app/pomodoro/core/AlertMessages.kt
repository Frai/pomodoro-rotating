package app.pomodoro.core

import kotlin.random.Random

/** Longest line, in characters: it has to be spoken within the time an alarm broadcast may run. */
const val MAX_MESSAGE_CHARS = 90

private val focusEnd = listOf(
    "Session done. You earned this break. Rest, then come back harder.",
    "One more session in the bank. Take your break. Don't waste it scrolling.",
    "Time. You showed up and did the work. Stand up, breathe, reset.",
    "Good. You didn't quit when it got boring. Take your break.",
    "Session complete. Discipline is a habit, and you just fed it.",
    "Done. Nobody did that for you. Now rest.",
    "Well done. Drink some water, move around, and be ready to go again.",
    "Another one finished. Comfort didn't win today. Take your break.",
    "That's the work. Hard part's over. Recover on purpose.",
    "Focus time is up. You earned the pause. Use it well.",
)

private val breakEnd = listOf(
    "Break's over. Get back to it.",
    "Time's up. Comfort is calling. Ignore it. Start the next session.",
    "Rest is done. Now go earn the next one.",
    "Up. No negotiating with yourself. Start the timer.",
    "Break's over. Nobody's coming to do it for you. Get after it.",
    "Back to work. Start small, start now, momentum does the rest.",
    "Discipline now, freedom later. Hit start.",
    "Stop thinking about it. Press start.",
    "You rested. Now work. Go.",
    "The excuse window is closed. Open the task and begin.",
)

/** The lines the phone may speak when [slot]'s alert goes off. */
fun alertMessages(slot: AlertSlot): List<String> = when (slot) {
    AlertSlot.FOCUS_END -> focusEnd
    AlertSlot.BREAK_END -> breakEnd
}

/**
 * Picks a line at random, never the one just used ([last]), so the same words
 * do not come twice in a row.
 */
fun pickMessageIndex(count: Int, last: Int?, random: Random): Int {
    require(count > 0) { "no messages to pick from" }
    if (count == 1 || last == null || last !in 0 until count) return random.nextInt(count)
    val pick = random.nextInt(count - 1)
    return if (pick >= last) pick + 1 else pick
}
