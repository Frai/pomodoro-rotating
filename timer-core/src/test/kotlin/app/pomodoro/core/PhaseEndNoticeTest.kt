package app.pomodoro.core

import kotlin.test.Test
import kotlin.test.assertEquals

class PhaseEndNoticeTest {
    private val timer = PomodoroTimer()

    @Test
    fun finishedFocusOffersTheShortBreak() {
        val next = timer.settle(timer.start(timer.initial(), 0), nowMs = 25 * 60_000L)
        val notice = timer.phaseEndNotice(Phase.FOCUS, next)
        assertEquals(PhaseEndNotice("Focus done", "Take a 5 min break.", "Start break"), notice)
    }

    @Test
    fun fourthFocusAnnouncesTheLongBreak() {
        val fourth = TimerState(Phase.FOCUS, session = 4, running = true, remainingMs = 0, startedAtMs = 0)
        val next = timer.settle(fourth, nowMs = 0)
        val notice = timer.phaseEndNotice(Phase.FOCUS, next)
        assertEquals("Cycle complete. Take a 15 min break.", notice.text)
        assertEquals("Start break", notice.actionLabel)
    }

    @Test
    fun finishedBreakPointsAtTheNextFocus() {
        val brk = TimerState(Phase.SHORT_BREAK, session = 2, running = true, remainingMs = 0, startedAtMs = 0)
        val next = timer.settle(brk, nowMs = 0)
        assertEquals(PhaseEndNotice("Break over", "Ready for focus 3 of 4.", "Start focus"), timer.phaseEndNotice(Phase.SHORT_BREAK, next))
    }

    @Test
    fun finishedLongBreakStartsANewCycle() {
        val long = TimerState(Phase.LONG_BREAK, session = 4, running = true, remainingMs = 0, startedAtMs = 0)
        val next = timer.settle(long, nowMs = 0)
        assertEquals("Ready for focus 1 of 4.", timer.phaseEndNotice(Phase.LONG_BREAK, next).text)
    }

    @Test
    fun partMinuteBreaksShowMinutesAndSeconds() {
        val odd = PomodoroTimer(TimerConfig(shortBreakMs = 90_000))
        val next = TimerState(Phase.SHORT_BREAK, 1, running = false, remainingMs = 90_000, startedAtMs = null)
        assertEquals("Take a 1:30 break.", odd.phaseEndNotice(Phase.FOCUS, next).text)
    }
}
