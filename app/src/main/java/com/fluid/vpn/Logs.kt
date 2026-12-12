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

    fun add(tag: String, message: String) {
        val entry = Entry(System.currentTimeMillis(), tag, message)
        synchronized(lock) {
            items.addLast(entry)
            while (items.size > MAX_ENTRIES) items.removeFirst()
        }
        version++
    }

    fun snapshot(): List<Entry> = synchronized(lock) { items.toList() }

    fun clear() {
        synchronized(lock) { items.clear() }
        version++
    }

    private val clock = SimpleDateFormat("HH:mm:ss", Locale.getDefault())

    fun formatTime(time: Long): String = clock.format(Date(time))
}
