package com.mokhalad.miratvlauncher.streaming

import android.view.KeyEvent
import org.junit.Assert.*
import org.junit.Test

class ReceiverOverlayPolicyTest {
    @Test fun hidingRequiresActualPlayback() {
        val policy = ReceiverOverlayPolicy()
        assertFalse(policy.hideIfPlaying())
        assertTrue(policy.visible)
        policy.setPlaying(true)
        assertTrue(policy.shouldScheduleHide())
        assertTrue(policy.hideIfPlaying())
        assertFalse(policy.visible)
        assertFalse(policy.shouldScheduleHide())
        policy.setPlaying(false)
        assertTrue(policy.visible)
        assertFalse(policy.shouldScheduleHide())
    }

    @Test fun firstNonVolumeKeyRevealsAndNextKeyRemainsAvailable() {
        val policy = ReceiverOverlayPolicy()
        policy.setPlaying(true)
        policy.hideIfPlaying()
        for (key in listOf(KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.KEYCODE_VOLUME_DOWN,
            KeyEvent.KEYCODE_VOLUME_MUTE, KeyEvent.KEYCODE_MUTE)) {
            if (!ReceiverOverlayPolicy.isVolumeKey(key)) policy.reveal()
            assertFalse(policy.visible)
        }
        for (key in listOf(KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_BACK,
            KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)) {
            assertFalse(ReceiverOverlayPolicy.isVolumeKey(key))
            assertTrue(policy.reveal())
            assertTrue(policy.shouldScheduleHide())
            assertFalse(policy.reveal())
            policy.hideIfPlaying()
        }
    }
}
