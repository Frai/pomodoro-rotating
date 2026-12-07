package app.pomodoro.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class OngoingNoticeTest {
    private val timer = PomodoroTimer()
    private val min = 60_000L

    @Test
    fun freshPhaseNeedsNoNotification() {
        assertNull(timer.ongoingNotice(timer.initial(), nowMs = 0))
    }

    @Test
    fun runningShowsSystemCountdown() {
        val running = timer.start(timer.initial(), nowMs = 0)
        val notice = assertNotNull(timer.ongoingNotice(running, nowMs = 10 * min))
        assertEquals("Focus", notice.title)
        assertEquals("Session 1 of 4", notice.text)
        assertEquals(15 * min, notice.countdownMs)
    }

    @Test
    fun pausedPartwayShowsFrozenTimeAndNoCountdown() {
        val paused = timer.pause(timer.start(timer.initial(), 0), nowMs = 10 * min)
        val notice = assertNotNull(timer.ongoingNotice(paused, nowMs = 99 * min))
        assertEquals("Focus paused", notice.title)
        assertEquals("15:00 left · Session 1 of 4", notice.text)
        assertNull(notice.countdownMs)
    }

    @Test
    fun pausedTimeRoundsUpToTheNextSecond() {
        val paused = timer.pause(timer.start(timer.initial(), 0), nowMs = 24 * min + 59_500)
        val notice = assertNotNull(timer.ongoingNotice(paused, nowMs = 0))
        assertEquals("0:01 left · Session 1 of 4", notice.text)
    }

    @Test
    fun skippedPhaseThatWaitsPausedNeedsNoNotification() {
        val brk = timer.skip(timer.initial(), nowMs = 0)
        assertNull(timer.ongoingNotice(brk, nowMs = 0))
    }

    @Test
    fun breaksAreNamedAndLongBreakShowsSessionFour() {
        val shortBreak = timer.start(timer.skip(timer.initial(), 0), nowMs = 0)
        assertEquals("Short break", assertNotNull(timer.ongoingNotice(shortBreak, 0)).title)

        val longBreak = TimerState(Phase.LONG_BREAK, session = 4, running = true, remainingMs = 15 * min, startedAtMs = 0)
        val notice = assertNotNull(timer.ongoingNotice(longBreak, nowMs = 0))
        assertEquals("Long break", notice.title)
        assertEquals("Session 4 of 4", notice.text)
    }

    @Test
    fun noticeNeverContainsUserText() {
        val running = timer.start(timer.initial(), nowMs = 0)
        val notice = assertNotNull(timer.ongoingNotice(running, nowMs = 0))
        assertEquals(setOf("Focus", "Session 1 of 4"), setOf(notice.title, notice.text))
    }
}
