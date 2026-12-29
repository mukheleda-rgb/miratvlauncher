package com.mokhalad.miratvlauncher.streaming

import java.util.Locale
import kotlin.math.roundToInt
import kotlin.math.roundToLong

internal object ReceiverTimeline {
    const val SCALE = 1000

    fun progress(position: Long, duration: Long): Int =
        if (duration <= 0) 0 else
            (position.coerceIn(0, duration).toDouble() / duration * SCALE).roundToInt()

    fun position(progress: Int, duration: Long): Long? =
        if (duration <= 0) null else
            (progress.coerceIn(0, SCALE).toDouble() / SCALE * duration).roundToLong()

    fun keyIncrement(duration: Long): Int =
        if (duration <= 0) 1 else
            (10000.0 / duration * SCALE).roundToInt().coerceIn(1, SCALE)

    fun time(millis: Long): String {
        val seconds = millis.coerceAtLeast(0L) / 1000L
        val hours = seconds / 3600L
        val minutes = (seconds / 60L) % 60L
        val remainder = seconds % 60L
        return if (hours > 0) String.format(Locale.ROOT, "%d:%02d:%02d", hours, minutes, remainder)
        else String.format(Locale.ROOT, "%d:%02d", minutes, remainder)
    }
}

internal fun isPrematureEnd(position: Long, duration: Long): Boolean =
    duration > 0 && position >= 0 && position < duration - 3000L

/** Three delayed retries per outage; only sustained playback replenishes the budget. */
internal class ReceiverRetryBudget {
    private var attempts = 0
    private var stableProgress = 0L

    fun nextDelay(): Long? {
        stableProgress = 0L
        if (attempts >= 3) return null
        return (1000L shl attempts++)
    }

    fun recordProgress(position: Long, previousPosition: Long) {
        val delta = position - previousPosition
        // Disregard seeks and backwards jumps when measuring a stable connection.
        if (delta in 1..2000L) {
            stableProgress += delta
            if (stableProgress >= 15000L) reset()
        } else if (delta < 0 || delta > 2000L) {
            stableProgress = 0L
        }
    }

    fun reset() {
        attempts = 0
        stableProgress = 0L
    }
}
