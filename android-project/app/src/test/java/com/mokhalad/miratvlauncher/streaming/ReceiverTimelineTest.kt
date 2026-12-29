package com.mokhalad.miratvlauncher.streaming

import org.junit.Assert.*
import org.junit.Test

class ReceiverTimelineTest {
    @Test fun positionRemainsAccurateAcrossLongMediaAndTwoMinuteMark() {
        val length = 2L * 60 * 60 * 1000
        for (position in listOf(0L, 120000L, 300000L, 3600000L, length)) {
            val progress = ReceiverTimeline.progress(position, length)
            val mapped = ReceiverTimeline.position(progress, length)!!
            assertTrue(kotlin.math.abs(mapped - position) <= length / ReceiverTimeline.SCALE)
        }
        assertEquals(500, ReceiverTimeline.progress(3600000, length))
        assertEquals(3600000L, ReceiverTimeline.position(500, length))
        assertEquals("1:00:00", ReceiverTimeline.time(3600000))
        assertEquals("2:00", ReceiverTimeline.time(120000))
        assertEquals(0, ReceiverTimeline.progress(-20, length))
        assertEquals(length, ReceiverTimeline.position(1200, length))
        assertNull(ReceiverTimeline.position(100, -9223372036854775807L))
        assertEquals(0, ReceiverTimeline.progress(100, 0))
    }

    @Test fun transientReadFailureHasBoundedRetriesAndRecovery() {
        val budget = ReceiverRetryBudget()
        assertEquals(1000L, budget.nextDelay())
        assertEquals(2000L, budget.nextDelay())
        // A user seek does not restore retry budget.
        budget.recordProgress(300000L, 120000L)
        assertEquals(4000L, budget.nextDelay())
        assertNull(budget.nextDelay())
        // A recovered stream plays continuously past the failure, restoring capacity.
        for (i in 1L..30L) budget.recordProgress(120000L + i * 500, 120000L + (i - 1) * 500)
        assertEquals(1000L, budget.nextDelay())
    }

    @Test fun actualEndIsNotRetried() {
        assertTrue(isPrematureEnd(120000L, 300000L))
        assertFalse(isPrematureEnd(299000L, 300000L))
        assertFalse(isPrematureEnd(300000L, 300000L))
        assertFalse(isPrematureEnd(120000L, -9223372036854775807L))
    }
}
