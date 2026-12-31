package com.mokhalad.miratvlauncher.ui

import android.view.KeyEvent

internal const val REMOTE_LONG_PRESS_MS = 500L

internal fun isRemoteActivationKey(code: Int): Boolean =
    code == KeyEvent.KEYCODE_DPAD_CENTER || code == KeyEvent.KEYCODE_ENTER ||
        code == KeyEvent.KEYCODE_NUMPAD_ENTER || code == KeyEvent.KEYCODE_BUTTON_A

internal data class RemoteHeldPress(val keyCode: Int, val deviceId: Int, val downTime: Long)

/** Tracks the specific press whose long action already fired across focus/window changes. */
internal class RemoteReleaseGate {
    private var armed: RemoteHeldPress? = null

    @Synchronized fun arm(press: RemoteHeldPress) {
        armed = press
    }

    @Synchronized fun consume(press: RemoteHeldPress, down: Boolean, released: Boolean, repeat: Int): Boolean {
        val old = armed ?: return false
        if (old.keyCode != press.keyCode || old.deviceId != press.deviceId) return false
        if (down && repeat == 0 && press.downTime != old.downTime) {
            // A new press is valid even if the old release was lost on a window transition.
            armed = null
            return false
        }
        if (released) {
            armed = null
            return true
        }
        return down
    }
}

internal object RemoteHoldReleaseGuard {
    private val gate = RemoteReleaseGate()
    fun arm(press: RemoteHeldPress) = gate.arm(press)
    fun consume(event: KeyEvent): Boolean = gate.consume(
        RemoteHeldPress(event.keyCode, event.deviceId, event.downTime),
        event.action == KeyEvent.ACTION_DOWN, event.action == KeyEvent.ACTION_UP, event.repeatCount)
}


/** Ignore orphan repeats/releases in a newly shown menu until a fresh press
 * starts in that window. A deliberate new activation still works normally. */
internal class MenuActivationGate {
    private val active = mutableSetOf<RemoteHeldPress>()

    fun consume(press: RemoteHeldPress, down: Boolean, released: Boolean, repeat: Int): Boolean {
        if (down && repeat == 0) {
            active.removeAll { it.keyCode == press.keyCode && it.deviceId == press.deviceId }
            active.add(press)
            return false
        }
        if (down) return press !in active
        if (released) return !active.remove(press)
        return false
    }
}
