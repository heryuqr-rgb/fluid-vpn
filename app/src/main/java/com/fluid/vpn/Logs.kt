package com.fluid.vpn

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Rolling log buffer. The service writes it, the log screen reads it.
 */
object LogStore {

    data class Entry(val time: Long, val tag: String, val message: String)

    private const val MAX_ENTRIES = 500

    private val lock = Any()
    private val items = ArrayDeque<Entry>()

    /** Changes on every write, so Compose can redraw the list. */
    var version by mutableStateOf(0)
        private set

    /** When paused, the screen keeps the lines it showed at pause time. */
    var paused by mutableStateOf(false)
        private set

    private var frozen: List<Entry> = emptyList()

    fun add(tag: String, message: String) {
        val entry = Entry(System.currentTimeMillis(), tag, message)
        synchronized(lock) {
            items.addLast(entry)
            while (items.size > MAX_ENTRIES) items.removeFirst()
        }
        version++
    }

    fun snapshot(): List<Entry> = if (paused) frozen else synchronized(lock) { items.toList() }

    fun togglePaused() {
        if (paused) {
            frozen = emptyList()
            paused = false
        } else {
            frozen = synchronized(lock) { items.toList() }
            paused = true
        }
        version++
    }

    fun clear() {
        synchronized(lock) { items.clear() }
        frozen = emptyList()
        version++
    }

    private val clockLock = Any()
    private val clock = SimpleDateFormat("HH:mm:ss", Locale.getDefault())

    fun formatTime(time: Long): String = synchronized(clockLock) { clock.format(Date(time)) }
}
