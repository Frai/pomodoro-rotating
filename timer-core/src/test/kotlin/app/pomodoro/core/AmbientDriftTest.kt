package app.pomodoro.core

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class AmbientDriftTest {
    @Test
    fun movesEveryMinute() {
        for (minute in 0L until 200L) {
            assertNotEquals(driftForMinute(minute), driftForMinute(minute + 1), "minute $minute")
        }
    }

    @Test
    fun staysWithinTheMargin() {
        for (minute in -50L..500L) {
            val d = driftForMinute(minute)
            assertTrue(abs(d.dx) <= MAX_DRIFT_DP && abs(d.dy) <= MAX_DRIFT_DP, "minute $minute gave $d")
        }
    }

    @Test
    fun sameMinuteSameAnswer() {
        assertEquals(driftForMinute(29_000_123), driftForMinute(29_000_123))
    }

    @Test
    fun visitsManyDifferentPlaces() {
        val seen = (0L until 100L).map(::driftForMinute).toSet()
        assertTrue(seen.size >= 8, "only ${seen.size} distinct positions")
    }
}
