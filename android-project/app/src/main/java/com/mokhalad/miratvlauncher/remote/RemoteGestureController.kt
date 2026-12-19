package com.mokhalad.miratvlauncher.remote

import com.mokhalad.miratvlauncher.settings.RemoteButtonBinding
import com.mokhalad.miratvlauncher.settings.RemotePressType

/** Main-thread state machine. Schedules a single click only when double-click is configured. */
class RemoteGestureController(
    private val schedule: (Long, () -> Unit) -> (() -> Unit),
    private val dispatch: (RemoteButtonBinding) -> Unit
) {
    data class Key(val deviceId: Int, val keyCode: Int, val scanCode: Int)
    private data class Held(
        val bindings: Map<RemotePressType, RemoteButtonBinding>,
        val second: Boolean,
        var longFired: Boolean = false,
        var cancelLong: (() -> Unit)? = null
    )
    private data class Click(val single: RemoteButtonBinding?, val cancel: () -> Unit)
    private val held = mutableMapOf<Key, Held>()
    private val pending = mutableMapOf<Key, Click>()

    fun down(key: Key, bindings: List<RemoteButtonBinding>, repeat: Int): Boolean {
        if (held.containsKey(key)) return true
        if (repeat != 0 || bindings.isEmpty()) return false
        val map = bindings.associateBy { it.pressType }
        val previous = pending.remove(key)
        previous?.cancel?.invoke()
        val state = Held(map, previous != null && map.containsKey(RemotePressType.DOUBLE))
        held[key] = state
        val long = map[RemotePressType.LONG]
        if (long != null) {
            state.cancelLong = schedule(550) {
                if (held[key] === state && !state.longFired) {
                    state.longFired = true
                    dispatch(long)
                }
            }
        }
        return true
    }

    fun up(key: Key, canceled: Boolean = false): Boolean {
        val state = held.remove(key) ?: return false
        state.cancelLong?.invoke()
        if (canceled || state.longFired) return true
        val single = state.bindings[RemotePressType.SINGLE]
        val double = state.bindings[RemotePressType.DOUBLE]
        if (state.second && double != null) {
            dispatch(double)
        } else if (double != null) {
            val cancel = schedule(320) {
                val previous = pending.remove(key)
                previous?.single?.let(dispatch)
            }
            pending[key] = Click(single, cancel)
        } else {
            single?.let(dispatch)
        }
        return true
    }

    fun clear() {
        held.values.forEach { it.cancelLong?.invoke() }
        pending.values.forEach { it.cancel() }
        held.clear()
        pending.clear()
    }
}
