package app.pomodoro.core

/** The two alerts a user can give their own voice: the end of a focus session and the end of a break. */
enum class AlertSlot { FOCUS_END, BREAK_END }

/** Which alert plays when [completed] runs out. Short and long breaks share one. */
fun alertSlotFor(completed: Phase): AlertSlot =
    if (completed == Phase.FOCUS) AlertSlot.FOCUS_END else AlertSlot.BREAK_END
