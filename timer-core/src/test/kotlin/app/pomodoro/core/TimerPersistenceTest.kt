package app.pomodoro.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TimerPersistenceTest {
    private val timer = PomodoroTimer()
    private val min = 60_000L

    @Test
    fun codecRoundTrips() {
        val snap = TimerSnapshot(Phase.LONG_BREAK, 4, true, 12 * min, 1_765_000_000_000L)
        assertEquals(snap, SnapshotCodec.decode(SnapshotCodec.encode(snap)))
    }

    @Test
    fun codecRejectsGarbage() {
        val bad = listOf(
            null,
            "",
            "hello",
            "v2|FOCUS|1|true|1000|1000",
            "v1|FOCUS|1|true|1000",
            "v1|FOCUS|1|true|1000|1000|extra",
            "v1|NAP|1|true|1000|1000",
            "v1|FOCUS|one|true|1000|1000",
            "v1|FOCUS|1|yes|1000|1000",
            "v1|FOCUS|1|true|lots|1000",
            "v1|FOCUS|1|true|1000|never",
            "v1|FOCUS|1|true|1000|1000" + "0".repeat(200),
        )
        for (text in bad) assertNull(SnapshotCodec.decode(text), "should reject: $text")
    }

    @Test
    fun pausedTimerRestoresExactlyWhateverTimePassed() {
        val paused = timer.pause(timer.start(timer.initial(), 0), 10 * min)
        val snap = timer.snapshot(paused, nowMs = 10 * min, wallNowMs = 1_000_000)
        val restored = assertNotNull(timer.restore(snap, nowMs = 5, wallNowMs = 1_000_000 + 3 * 60 * min))
        assertFalse(restored.running)
        assertEquals(15 * min, timer.remainingMs(restored, nowMs = 99 * min))
    }

    @Test
    fun runningTimerKeepsCountingAcrossAProcessKill() {
        val running = timer.start(timer.initial(), nowMs = 0)
        val snap = timer.snapshot(running, nowMs = 5 * min, wallNowMs = 1_000_000) // 20 min left
        // process dies; new process starts 4 minutes later with a fresh monotonic clock
        val restored = assertNotNull(timer.restore(snap, nowMs = 777, wallNowMs = 1_000_000 + 4 * min))
        assertTrue(restored.running)
        assertEquals(16 * min, timer.remainingMs(restored, nowMs = 777))
        assertEquals(15 * min, timer.remainingMs(restored, nowMs = 777 + min))
    }

    @Test
    fun timerThatRanOutWhileAwayAdvancesAndWaits() {
        val running = timer.start(timer.initial(), nowMs = 0)
        val snap = timer.snapshot(running, nowMs = 20 * min, wallNowMs = 1_000_000) // 5 min left
        val restored = assertNotNull(timer.restore(snap, nowMs = 0, wallNowMs = 1_000_000 + 30 * min))
        val settled = timer.settle(restored, nowMs = 0)
        assertEquals(Phase.SHORT_BREAK, settled.phase)
        assertFalse(settled.running)
        assertEquals(5 * min, settled.remainingMs)
    }

    @Test
    fun wallClockGoingBackwardsDoesNotAddTime() {
        val running = timer.start(timer.initial(), nowMs = 0)
        val snap = timer.snapshot(running, nowMs = 5 * min, wallNowMs = 1_000_000)
        val restored = assertNotNull(timer.restore(snap, nowMs = 0, wallNowMs = 500_000))
        assertEquals(20 * min, timer.remainingMs(restored, nowMs = 0))
    }

    @Test
    fun snapshotsThatDoNotFitTheConfigAreRejected() {
        val tooLong = TimerSnapshot(Phase.FOCUS, 1, false, 26 * min, 0)
        val negative = TimerSnapshot(Phase.FOCUS, 1, false, -1, 0)
        val sessionZero = TimerSnapshot(Phase.FOCUS, 0, false, min, 0)
        val sessionFive = TimerSnapshot(Phase.FOCUS, 5, false, min, 0)
        for (snap in listOf(tooLong, negative, sessionZero, sessionFive)) {
            assertNull(timer.restore(snap, nowMs = 0, wallNowMs = 0), "should reject: $snap")
        }
    }
}
