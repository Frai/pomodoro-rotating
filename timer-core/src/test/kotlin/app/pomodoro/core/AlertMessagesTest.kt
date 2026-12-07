package app.pomodoro.core

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class AlertMessagesTest {
    @Test
    fun everySlotHasEnoughVariety() {
        for (slot in AlertSlot.entries) {
            val lines = alertMessages(slot)
            assertTrue(lines.size >= 8, "$slot has only ${lines.size} lines")
            assertEquals(lines.size, lines.toSet().size, "$slot has duplicate lines")
        }
    }

    @Test
    fun linesAreShortEnoughToSpeakInTime() {
        for (slot in AlertSlot.entries) for (line in alertMessages(slot)) {
            assertTrue(line.isNotBlank())
            assertTrue(line.length <= MAX_MESSAGE_CHARS, "${line.length} chars: $line")
        }
    }

    @Test
    fun neverRepeatsTheLastLine() {
        val random = Random(7)
        for (last in 0 until 10) repeat(500) {
            assertNotEquals(last, pickMessageIndex(10, last, random))
        }
    }

    @Test
    fun withNoHistoryEveryLineCanBePicked() {
        val random = Random(3)
        val seen = (1..500).map { pickMessageIndex(10, null, random) }.toSet()
        assertEquals((0 until 10).toSet(), seen)
    }

    @Test
    fun afterAnyLineEveryOtherLineStaysReachable() {
        val random = Random(11)
        val seen = (1..500).map { pickMessageIndex(10, 4, random) }.toSet()
        assertEquals((0 until 10).toSet() - 4, seen)
    }

    @Test
    fun aSingleLineIsAllowedToRepeat() {
        assertEquals(0, pickMessageIndex(1, 0, Random(1)))
    }

    @Test
    fun noLinesIsAnError() {
        assertFailsWith<IllegalArgumentException> { pickMessageIndex(0, null, Random(1)) }
    }
}
