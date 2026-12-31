package com.mokhalad.miratvlauncher.streaming

import android.view.KeyEvent

/** Only actual playback may hide the overlay. The first non-volume input wakes it. */
internal class ReceiverOverlayPolicy {
    var visible: Boolean = true
        private set
    private var playing = false

    fun setPlaying(value: Boolean) {
        playing = value
        if (!value) visible = true
    }

    fun shouldScheduleHide(): Boolean = playing && visible

    fun hideIfPlaying(): Boolean {
        if (!shouldScheduleHide()) return false
        visible = false
        return true
    }

    fun reveal(): Boolean {
        if (visible) return false
        visible = true
        return true
    }

    companion object {
        fun isVolumeKey(key: Int): Boolean = key == KeyEvent.KEYCODE_VOLUME_UP ||
            key == KeyEvent.KEYCODE_VOLUME_DOWN || key == KeyEvent.KEYCODE_VOLUME_MUTE ||
            key == KeyEvent.KEYCODE_MUTE
    }
}
