package com.mokhalad.miratvlauncher.ui

import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class MatchRotationTest {
    @Test fun allFixturesRotateAndWrap() = runTest {
        assertEquals((0..11).toList() + listOf(0, 1), matchRotation(12).take(14).toList())
        assertEquals(13 * MATCH_ROTATION_MILLIS, testScheduler.currentTime)
    }

    @Test fun emptyAndSingleFixtureDoNotStartTimer() = runTest {
        assertEquals(emptyList<Int>(), matchRotation(0).toList())
        assertEquals(listOf(0), matchRotation(1).toList())
        assertEquals(0L, testScheduler.currentTime)
    }
}
