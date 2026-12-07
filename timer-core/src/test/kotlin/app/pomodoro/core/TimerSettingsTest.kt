package app.pomodoro.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TimerSettingsTest {
    private val min = 60_000L

    @Test
    fun configsFromMinutesRespectLimits() {
        assertNotNull(timerConfigOfMinutes(1, 1, 1, 2))
        assertNotNull(timerConfigOfMinutes(120, 60, 120, 8))
        assertNull(timerConfigOfMinutes(0, 5, 15, 4))
        assertNull(timerConfigOfMinutes(121, 5, 15, 4))
        assertNull(timerConfigOfMinutes(25, 61, 15, 4))
        assertNull(timerConfigOfMinutes(25, 5, 121, 4))
        assertNull(timerConfigOfMinutes(25, 5, 15, 1))
        assertNull(timerConfigOfMinutes(25, 5, 15, 9))
    }

    @Test
    fun defaultAndPresetsAreValid() {
        assertTrue(TimerConfig().isValid())
        assertTrue(Presets.classic.isValid())
        assertTrue(Presets.deepWork.isValid())
        assertEquals(50, Presets.deepWork.focusMinutes)
        assertEquals(10, Presets.deepWork.shortBreakMinutes)
    }

    @Test
    fun partMinuteOrOutOfRangeConfigsAreNotValid() {
        assertFalse(TimerConfig(focusMs = 90_000).isValid())
        assertFalse(TimerConfig(sessionsPerCycle = 1).isValid())
    }

    @Test
    fun codecRoundTripsAndRejectsGarbage() {
        val config = assertNotNull(timerConfigOfMinutes(50, 10, 30, 4))
        assertEquals(config, ConfigCodec.decode(ConfigCodec.encode(config)))
        val bad = listOf(null, "", "c2|25|5|15|4", "c1|25|5|15", "c1|25|5|15|4|9", "c1|x|5|15|4", "c1|0|5|15|4", "c1|25|5|15|99", "c1|25|5|15|4" + "0".repeat(60))
        for (text in bad) assertNull(ConfigCodec.decode(text), "should reject: $text")
    }

    @Test
    fun coarseSteppersMoveInFivesWithOneMinuteAsTheLowestStop() {
        val range = ConfigLimits.focusMinutes
        assertEquals(30, nextMinutes(25, up = true, range = range, coarse = true))
        assertEquals(20, nextMinutes(25, up = false, range = range, coarse = true))
        assertEquals(5, nextMinutes(1, up = true, range = range, coarse = true))
        assertEquals(1, nextMinutes(5, up = false, range = range, coarse = true))
        assertEquals(1, nextMinutes(1, up = false, range = range, coarse = true))
        assertEquals(5, nextMinutes(6, up = false, range = range, coarse = true))
        assertEquals(120, nextMinutes(120, up = true, range = range, coarse = true))
    }

    @Test
    fun fineSteppersMoveByOneAndStayInRange() {
        val range = ConfigLimits.shortBreakMinutes
        assertEquals(6, nextMinutes(5, up = true, range = range, coarse = false))
        assertEquals(4, nextMinutes(5, up = false, range = range, coarse = false))
        assertEquals(1, nextMinutes(1, up = false, range = range, coarse = false))
        assertEquals(60, nextMinutes(60, up = true, range = range, coarse = false))
    }

    @Test
    fun onlyAFreshIdlePhaseCanBeEdited() {
        val timer = PomodoroTimer()
        assertTrue(timer.canEditConfig(timer.initial()))
        assertTrue(timer.canEditConfig(timer.skip(timer.initial(), 0))) // fresh break, waiting
        val running = timer.start(timer.initial(), 0)
        assertFalse(timer.canEditConfig(running))
        val pausedPartway = timer.pause(running, nowMs = 5 * min)
        assertFalse(timer.canEditConfig(pausedPartway))
    }

    @Test
    fun changingLengthsKeepsPhaseAndSession() {
        val old = PomodoroTimer()
        val newTimer = PomodoroTimer(assertNotNull(timerConfigOfMinutes(50, 10, 30, 4)))
        val waitingBreak = TimerState(Phase.SHORT_BREAK, session = 2, running = false, remainingMs = 5 * min, startedAtMs = null)
        val after = old.stateAfterConfigChange(waitingBreak, newTimer)
        assertEquals(Phase.SHORT_BREAK, after.phase)
        assertEquals(2, after.session)
        assertEquals(10 * min, after.remainingMs)
        assertFalse(after.running)
    }

    @Test
    fun changingSessionCountStartsAFreshCycle() {
        val old = PomodoroTimer()
        val newTimer = PomodoroTimer(assertNotNull(timerConfigOfMinutes(25, 5, 15, 2)))
        val longBreak = TimerState(Phase.LONG_BREAK, session = 4, running = false, remainingMs = 15 * min, startedAtMs = null)
        val after = old.stateAfterConfigChange(longBreak, newTimer)
        assertEquals(Phase.FOCUS, after.phase)
        assertEquals(1, after.session)
        assertEquals(25 * min, after.remainingMs)
    }

    @Test
    fun shorterConfigStillRestoresSavedIdleStateAfterTheChange() {
        val old = PomodoroTimer()
        val newTimer = PomodoroTimer(assertNotNull(timerConfigOfMinutes(1, 1, 1, 4)))
        val after = old.stateAfterConfigChange(old.initial(), newTimer)
        val snapshot = newTimer.snapshot(after, nowMs = 0, wallNowMs = 0)
        assertNotNull(newTimer.restore(snapshot, nowMs = 0, wallNowMs = 0))
    }
}
