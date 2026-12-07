package app.pomodoro.core

import kotlin.test.Test
import kotlin.test.assertEquals

class AlertSlotTest {
    @Test
    fun focusEndUsesTheFocusSlot() {
        assertEquals(AlertSlot.FOCUS_END, alertSlotFor(Phase.FOCUS))
    }

    @Test
    fun bothKindsOfBreakShareTheBreakSlot() {
        assertEquals(AlertSlot.BREAK_END, alertSlotFor(Phase.SHORT_BREAK))
        assertEquals(AlertSlot.BREAK_END, alertSlotFor(Phase.LONG_BREAK))
    }
}
