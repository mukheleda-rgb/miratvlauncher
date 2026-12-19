package com.mokhalad.miratvlauncher.remote

import android.view.InputDevice
import android.view.KeyEvent
import com.mokhalad.miratvlauncher.settings.MiraSettings
import com.mokhalad.miratvlauncher.settings.RemoteActionType
import com.mokhalad.miratvlauncher.settings.RemoteButtonBinding
import com.mokhalad.miratvlauncher.settings.RemoteButtonId
import com.mokhalad.miratvlauncher.settings.RemotePressType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class RemoteKeyEventLog(
    val keyCode: Int,
    val scanCode: Int,
    val action: String,
    val repeatCount: Int,
    val deviceId: Int,
    val source: String,
    val detectedButtonName: String,
    val receivedByAccessibility: Boolean,
    val timestampMs: Long = System.currentTimeMillis()
)

object RemoteKeyDiagnosticsBus {
    private val _testerActive = MutableStateFlow(false)
    val testerActive: StateFlow<Boolean> = _testerActive.asStateFlow()

    private val _lastEvent = MutableStateFlow<RemoteKeyEventLog?>(null)
    val lastEvent: StateFlow<RemoteKeyEventLog?> = _lastEvent.asStateFlow()

    private val _history = MutableStateFlow<List<RemoteKeyEventLog>>(emptyList())
    val history: StateFlow<List<RemoteKeyEventLog>> = _history.asStateFlow()

    fun setTesterActive(active: Boolean) {
        _testerActive.value = active
    }

    fun emit(log: RemoteKeyEventLog) {
        _lastEvent.value = log
        _history.value = (listOf(log) + _history.value).take(20)
    }

    fun clear() {
        _lastEvent.value = null
        _history.value = emptyList()
    }
}

class RemoteKeyMapper {

    private var lastUpKeyCode: Int = KeyEvent.KEYCODE_UNKNOWN
    private var lastUpTimestampMs: Long = 0L

    private val neverInterceptKeys = setOf(
        KeyEvent.KEYCODE_POWER,
        KeyEvent.KEYCODE_SLEEP,
        KeyEvent.KEYCODE_WAKEUP,
        KeyEvent.KEYCODE_HOME,
        KeyEvent.KEYCODE_VOLUME_UP,
        KeyEvent.KEYCODE_VOLUME_DOWN,
        KeyEvent.KEYCODE_VOLUME_MUTE,
        KeyEvent.KEYCODE_DPAD_UP,
        KeyEvent.KEYCODE_DPAD_DOWN,
        KeyEvent.KEYCODE_DPAD_LEFT,
        KeyEvent.KEYCODE_DPAD_RIGHT,
        KeyEvent.KEYCODE_DPAD_CENTER,
        KeyEvent.KEYCODE_ENTER
    )

    fun isProtectedSystemKey(keyCode: Int): Boolean = keyCode in neverInterceptKeys

    fun resolveStandardButton(keyCode: Int): RemoteButtonId? = when (keyCode) {
        KeyEvent.KEYCODE_PROG_RED -> RemoteButtonId.RED
        KeyEvent.KEYCODE_PROG_GREEN -> RemoteButtonId.GREEN
        KeyEvent.KEYCODE_PROG_YELLOW -> RemoteButtonId.YELLOW
        KeyEvent.KEYCODE_PROG_BLUE -> RemoteButtonId.BLUE
        else -> null
    }

    fun matchButtonId(
        keyCode: Int,
        scanCode: Int,
        bindings: List<RemoteButtonBinding>
    ): RemoteButtonId? {
        // Prefer user-calibrated ScanCode / KeyCode from Xiaomi Remote Key Tester first.
        val customMatch = bindings.firstOrNull { binding ->
            binding.enabled && (
                (binding.customScanCode != null && binding.customScanCode == scanCode && scanCode != 0) ||
                    (binding.customKeyCode != null && binding.customKeyCode == keyCode)
                )
        }
        if (customMatch != null) return customMatch.buttonId

        return resolveStandardButton(keyCode)
    }

    fun detectPressType(event: KeyEvent, nowMs: Long = System.currentTimeMillis()): RemotePressType? {
        return when (event.action) {
            KeyEvent.ACTION_DOWN -> {
                if (event.repeatCount == 1 || (event.flags and KeyEvent.FLAG_LONG_PRESS) != 0) {
                    RemotePressType.LONG
                } else {
                    null
                }
            }
            KeyEvent.ACTION_UP -> {
                if (event.isLongPress) {
                    null
                } else if (lastUpKeyCode == event.keyCode && (nowMs - lastUpTimestampMs) in 80L..380L) {
                    lastUpKeyCode = KeyEvent.KEYCODE_UNKNOWN
                    lastUpTimestampMs = 0L
                    RemotePressType.DOUBLE
                } else {
                    lastUpKeyCode = event.keyCode
                    lastUpTimestampMs = nowMs
                    RemotePressType.SINGLE
                }
            }
            else -> null
        }
    }

    fun findBindingForEvent(
        settings: MiraSettings,
        keyCode: Int,
        scanCode: Int,
        pressType: RemotePressType
    ): RemoteButtonBinding? {
        val buttonId = matchButtonId(keyCode, scanCode, settings.remoteBindings) ?: return null
        val exact = settings.remoteBindings.firstOrNull {
            it.enabled && it.buttonId == buttonId && it.pressType == pressType && it.action != RemoteActionType.NONE
        }
        if (exact != null) return exact

        // If user only configured SINGLE for this button, ignore DOUBLE gracefully rather than dropping.
        if (pressType == RemotePressType.DOUBLE) {
            return settings.remoteBindings.firstOrNull {
                it.enabled && it.buttonId == buttonId && it.pressType == RemotePressType.SINGLE && it.action != RemoteActionType.NONE
            }
        }
        return null
    }

    fun toDiagnosticLog(
        event: KeyEvent,
        receivedByAccessibility: Boolean,
        settings: MiraSettings
    ): RemoteKeyEventLog {
        val actionLabel = when (event.action) {
            KeyEvent.ACTION_DOWN -> "ACTION_DOWN"
            KeyEvent.ACTION_UP -> "ACTION_UP"
            KeyEvent.ACTION_MULTIPLE -> "ACTION_MULTIPLE"
            else -> "ACTION_${event.action}"
        }
        val sourceLabel = describeSource(event.source)
        val matched = matchButtonId(event.keyCode, event.scanCode, settings.remoteBindings)
        val name = matched?.name ?: KeyEvent.keyCodeToString(event.keyCode)
        return RemoteKeyEventLog(
            keyCode = event.keyCode,
            scanCode = event.scanCode,
            action = actionLabel,
            repeatCount = event.repeatCount,
            deviceId = event.deviceId,
            source = sourceLabel,
            detectedButtonName = name,
            receivedByAccessibility = receivedByAccessibility
        )
    }

    private fun describeSource(source: Int): String = buildList {
        if ((source and InputDevice.SOURCE_DPAD) == InputDevice.SOURCE_DPAD) add("DPAD")
        if ((source and InputDevice.SOURCE_KEYBOARD) == InputDevice.SOURCE_KEYBOARD) add("KEYBOARD")
        if ((source and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD) add("GAMEPAD")
        if ((source and InputDevice.SOURCE_BLUETOOTH_STYLUS) == InputDevice.SOURCE_BLUETOOTH_STYLUS) add("BT")
    }.ifEmpty { listOf("0x${source.toString(16)}") }.joinToString(" | ")
}
