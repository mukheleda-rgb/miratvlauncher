package com.mokhalad.miratvlauncher

import com.mokhalad.miratvlauncher.ui.*
import org.junit.Assert.*
import org.junit.Test

class RemoteHoldReleaseTest {
    @Test fun holdHasOneThresholdAndConsumesRepeatsAndRelease() {
        assertEquals(500L, REMOTE_LONG_PRESS_MS)
        val gate = RemoteReleaseGate()
        val press = RemoteHeldPress(23, 1, 1000)
        assertFalse(gate.consume(press, down = true, released = false, repeat = 0))
        gate.arm(press)
        assertTrue(gate.consume(press, down = true, released = false, repeat = 2))
        assertTrue(gate.consume(press, down = false, released = true, repeat = 0))
        assertFalse(gate.consume(press, down = false, released = true, repeat = 0))
    }

    @Test fun newPressAndOtherButtonsAreNotBlocked() {
        val gate = RemoteReleaseGate()
        val held = RemoteHeldPress(23, 1, 1000)
        gate.arm(held)
        assertFalse(gate.consume(held.copy(keyCode = 21), true, false, 0))
        assertFalse(gate.consume(held.copy(deviceId = 2), true, false, 0))
        val newPress = held.copy(downTime = 3000)
        assertFalse(gate.consume(newPress, true, false, 0))
        assertFalse(gate.consume(newPress, false, true, 0))
    }
    @Test fun newlyOpenedMenuDropsOrphanRepeatsAndReleaseButAcceptsNewPress() {
        val gate = MenuActivationGate()
        val held = RemoteHeldPress(23, 1, 1000)
        assertTrue(gate.consume(held, down = true, released = false, repeat = 2))
        assertTrue(gate.consume(held, down = false, released = true, repeat = 0))
        assertTrue(gate.consume(held, down = false, released = true, repeat = 0))
        val next = held.copy(downTime = 2000)
        assertFalse(gate.consume(next, down = true, released = false, repeat = 0))
        assertFalse(gate.consume(next, down = true, released = false, repeat = 1))
        assertFalse(gate.consume(next, down = false, released = true, repeat = 0))
    }
}
