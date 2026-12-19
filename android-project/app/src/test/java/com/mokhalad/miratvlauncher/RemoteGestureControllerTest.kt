package com.mokhalad.miratvlauncher

import com.mokhalad.miratvlauncher.remote.RemoteGestureController
import com.mokhalad.miratvlauncher.settings.*
import org.junit.Assert.*
import org.junit.Test

class RemoteGestureControllerTest {
    private class Clock {
        var now = 0L
        data class Task(val at: Long, val run: () -> Unit, var cancelled: Boolean = false)
        val tasks = mutableListOf<Task>()
        fun schedule(delay: Long, action: () -> Unit): () -> Unit {
            val task = Task(now + delay, action)
            tasks.add(task)
            return { task.cancelled = true }
        }
        fun advance(ms: Long) {
            val end = now + ms
            while (true) {
                val next = tasks.filter { !it.cancelled && it.at <= end }.minByOrNull { it.at } ?: break
                next.cancelled = true
                now = next.at
                next.run()
            }
            now = end
        }
    }
    private val key = RemoteGestureController.Key(1, 183, 398)
    private fun binding(type: RemotePressType) = RemoteButtonBinding(RemoteButtonId.RED, type, RemoteActionType.TOGGLE_MAIN_PANEL)

    @Test fun singleImmediateWithoutDouble() {
        val clock = Clock(); val actions = mutableListOf<RemotePressType>()
        val c = RemoteGestureController(clock::schedule) { actions.add(it.pressType) }
        assertTrue(c.down(key, listOf(binding(RemotePressType.SINGLE)), 0))
        assertTrue(c.up(key))
        assertEquals(listOf(RemotePressType.SINGLE), actions)
    }
    @Test fun doubleSuppressesSingle() {
        val clock = Clock(); val actions = mutableListOf<RemotePressType>()
        val c = RemoteGestureController(clock::schedule) { actions.add(it.pressType) }
        val bindings = listOf(binding(RemotePressType.SINGLE), binding(RemotePressType.DOUBLE))
        c.down(key, bindings, 0); c.up(key); clock.advance(100)
        c.down(key, bindings, 0); c.up(key); clock.advance(600)
        assertEquals(listOf(RemotePressType.DOUBLE), actions)
    }
    @Test fun longOnceAndNoSingleOnRelease() {
        val clock = Clock(); val actions = mutableListOf<RemotePressType>()
        val c = RemoteGestureController(clock::schedule) { actions.add(it.pressType) }
        val bindings = listOf(binding(RemotePressType.SINGLE), binding(RemotePressType.LONG))
        c.down(key, bindings, 0); clock.advance(600)
        c.down(key, bindings, 1); clock.advance(600); c.up(key)
        assertEquals(listOf(RemotePressType.LONG), actions)
    }
    @Test fun unmappedAndCancelled() {
        val clock = Clock(); val actions = mutableListOf<RemotePressType>()
        val c = RemoteGestureController(clock::schedule) { actions.add(it.pressType) }
        assertFalse(c.down(key, emptyList(), 0)); assertFalse(c.up(key))
        c.down(key, listOf(binding(RemotePressType.SINGLE)), 0); c.up(key, true)
        assertTrue(actions.isEmpty())
    }
}
