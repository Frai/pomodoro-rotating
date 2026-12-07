package app.pomodoro.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PomodoroTimerTest {
    private val timer = PomodoroTimer()
    private val min = 60_000L

    @Test
    fun startsPausedAtFullFocus() {
        val s = timer.initial()
        assertEquals(Phase.FOCUS, s.phase)
        assertEquals(1, s.session)
        assertFalse(s.running)
        assertEquals(25 * min, timer.remainingMs(s, nowMs = 123))
        assertEquals(0f, timer.progress(s, 123))
    }

    @Test
    fun remainingCountsDownFromTheMonotonicClock() {
        val s = timer.start(timer.initial(), nowMs = 1_000)
        assertEquals(25 * min - 90_000, timer.remainingMs(s, nowMs = 1_000 + 90_000))
    }

    @Test
    fun pauseFreezesRemainingTime() {
        val running = timer.start(timer.initial(), nowMs = 0)
        val paused = timer.pause(running, nowMs = 10 * min)
        assertFalse(paused.running)
        assertEquals(15 * min, paused.remainingMs)
        assertEquals(15 * min, timer.remainingMs(paused, nowMs = 99 * min))
    }

    @Test
    fun resumeContinuesFromPausedTime() {
        val paused = timer.pause(timer.start(timer.initial(), 0), nowMs = 10 * min)
        val resumed = timer.start(paused, nowMs = 50 * min)
        assertEquals(10 * min, timer.remainingMs(resumed, nowMs = 55 * min))
    }

    @Test
    fun clockGoingBackwardsNeverIncreasesRemaining() {
        val s = timer.start(timer.initial(), nowMs = 10_000)
        assertEquals(25 * min, timer.remainingMs(s, nowMs = 5_000))
    }

    @Test
    fun progressIsHalfAtHalfway() {
        val s = timer.start(timer.initial(), 0)
        assertEquals(0.5f, timer.progress(s, nowMs = (12.5 * min).toLong()), 0.0001f)
    }

    @Test
    fun settleDoesNothingWhileTimeRemains() {
        val s = timer.start(timer.initial(), 0)
        assertEquals(s, timer.settle(s, nowMs = 24 * min))
    }

    @Test
    fun finishedFocusMovesToShortBreakAndWaitsForUser() {
        val s = timer.start(timer.initial(), 0)
        val next = timer.settle(s, nowMs = 25 * min)
        assertEquals(Phase.SHORT_BREAK, next.phase)
        assertEquals(1, next.session)
        assertFalse(next.running)
        assertEquals(5 * min, next.remainingMs)
    }

    @Test
    fun fourthFocusLeadsToLongBreak() {
        var s = timer.initial()
        repeat(3) {
            s = timer.skip(s, 0) // focus -> short break
            s = timer.skip(s, 0) // short break -> next focus
        }
        assertEquals(Phase.FOCUS, s.phase)
        assertEquals(4, s.session)
        s = timer.skip(s, 0)
        assertEquals(Phase.LONG_BREAK, s.phase)
        assertEquals(4, s.session)
        assertEquals(15 * min, s.remainingMs)
    }

    @Test
    fun longBreakStartsANewCycle() {
        val longBreak = TimerState(Phase.LONG_BREAK, session = 4, running = false, remainingMs = 15 * min, startedAtMs = null)
        val next = timer.skip(longBreak, 0)
        assertEquals(Phase.FOCUS, next.phase)
        assertEquals(1, next.session)
    }

    @Test
    fun shortBreakAdvancesTheSessionCount() {
        val brk = TimerState(Phase.SHORT_BREAK, session = 2, running = false, remainingMs = 5 * min, startedAtMs = null)
        val next = timer.skip(brk, 0)
        assertEquals(Phase.FOCUS, next.phase)
        assertEquals(3, next.session)
    }

    @Test
    fun skipKeepsRunningStatusAndRestartsClock() {
        val running = timer.start(timer.initial(), 0)
        val skipped = timer.skip(running, nowMs = 7 * min)
        assertTrue(skipped.running)
        assertEquals(Phase.SHORT_BREAK, skipped.phase)
        assertEquals(5 * min, timer.remainingMs(skipped, nowMs = 7 * min))
        assertEquals(4 * min, timer.remainingMs(skipped, nowMs = 8 * min))
    }

    @Test
    fun skipWhilePausedStaysPaused() {
        val skipped = timer.skip(timer.initial(), 0)
        assertFalse(skipped.running)
    }

    @Test
    fun resetRestoresFullPhaseAndKeepsStatus() {
        val running = timer.start(timer.initial(), 0)
        val reset = timer.reset(running, nowMs = 10 * min)
        assertTrue(reset.running)
        assertEquals(25 * min, timer.remainingMs(reset, nowMs = 10 * min))

        val paused = timer.pause(running, nowMs = 10 * min)
        val resetPaused = timer.reset(paused, nowMs = 11 * min)
        assertFalse(resetPaused.running)
        assertEquals(25 * min, resetPaused.remainingMs)
    }

    @Test
    fun toggleStartsThenPauses() {
        val a = timer.toggle(timer.initial(), 0)
        assertTrue(a.running)
        val b = timer.toggle(a, 5_000)
        assertFalse(b.running)
        assertEquals(25 * min - 5_000, b.remainingMs)
    }

    @Test
    fun customConfigIsRespected() {
        val short = PomodoroTimer(TimerConfig(focusMs = 10_000, shortBreakMs = 2_000, longBreakMs = 4_000, sessionsPerCycle = 2))
        var s = short.start(short.initial(), 0)
        s = short.settle(s, 10_000)
        assertEquals(Phase.SHORT_BREAK, s.phase)
        assertEquals(2_000, s.remainingMs)
        s = short.skip(s, 0) // short break -> focus 2
        assertEquals(2, s.session)
        assertEquals(Phase.LONG_BREAK, short.skip(s, 0).phase)
    }
}
