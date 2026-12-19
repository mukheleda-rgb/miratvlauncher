package com.mokhalad.miratvlauncher

import android.view.KeyEvent
import com.mokhalad.miratvlauncher.remote.RemoteKeyMapper
import com.mokhalad.miratvlauncher.settings.MiraSettings
import com.mokhalad.miratvlauncher.settings.RemoteActionType
import com.mokhalad.miratvlauncher.settings.RemoteButtonBinding
import com.mokhalad.miratvlauncher.settings.RemoteButtonId
import com.mokhalad.miratvlauncher.settings.RemotePressType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RemoteKeyMapperTest {

    private val mapper = RemoteKeyMapper()

    @Test
    fun protectedSystemKeysAreNeverIntercepted() {
        assertTrue(mapper.isProtectedSystemKey(KeyEvent.KEYCODE_POWER))
        assertTrue(mapper.isProtectedSystemKey(KeyEvent.KEYCODE_HOME))
        assertTrue(mapper.isProtectedSystemKey(KeyEvent.KEYCODE_VOLUME_UP))
        assertTrue(mapper.isProtectedSystemKey(KeyEvent.KEYCODE_VOLUME_DOWN))
        assertTrue(mapper.isProtectedSystemKey(KeyEvent.KEYCODE_DPAD_CENTER))
        assertFalse(mapper.isProtectedSystemKey(KeyEvent.KEYCODE_PROG_RED))
    }

    @Test
    fun standardFourColorButtonsMapCorrectly() {
        assertEquals(RemoteButtonId.RED, mapper.resolveStandardButton(KeyEvent.KEYCODE_PROG_RED))
        assertEquals(RemoteButtonId.GREEN, mapper.resolveStandardButton(KeyEvent.KEYCODE_PROG_GREEN))
        assertEquals(RemoteButtonId.YELLOW, mapper.resolveStandardButton(KeyEvent.KEYCODE_PROG_YELLOW))
        assertEquals(RemoteButtonId.BLUE, mapper.resolveStandardButton(KeyEvent.KEYCODE_PROG_BLUE))
        assertNull(mapper.resolveStandardButton(KeyEvent.KEYCODE_0))
    }

    @Test
    fun customXiaomiScanCodeOverridesStandardMapping() {
        val customBindings = listOf(
            RemoteButtonBinding(
                buttonId = RemoteButtonId.RED,
                pressType = RemotePressType.SINGLE,
                action = RemoteActionType.TOGGLE_MAIN_PANEL,
                customScanCode = 398,
                customKeyCode = 183
            )
        )
        val settings = MiraSettings(remoteBindings = customBindings)
        val matched = mapper.findBindingForEvent(
            settings = settings,
            keyCode = 183,
            scanCode = 398,
            pressType = RemotePressType.SINGLE
        )
        assertEquals(RemoteActionType.TOGGLE_MAIN_PANEL, matched?.action)
    }

    @Test
    fun disabledBindingReturnsNull() {
        val settings = MiraSettings(
            remoteBindings = listOf(
                RemoteButtonBinding(
                    buttonId = RemoteButtonId.BLUE,
                    pressType = RemotePressType.SINGLE,
                    action = RemoteActionType.OPEN_SYSTEM_QUICK_PANEL,
                    enabled = false
                )
            )
        )
        val result = mapper.findBindingForEvent(
            settings = settings,
            keyCode = KeyEvent.KEYCODE_PROG_BLUE,
            scanCode = 0,
            pressType = RemotePressType.SINGLE
        )
        assertNull(result)
    }
}
