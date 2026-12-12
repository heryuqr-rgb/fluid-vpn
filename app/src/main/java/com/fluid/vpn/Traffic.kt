package com.fluid.vpn

import java.io.File
import java.util.Locale

/**
 * Reads the byte counters of the TUN interface.
 */
object TrafficMeter {

    private const val TUN_NAME = "tun0"

    fun read(): Pair<Long, Long>? {
        readSysfs()?.let { return it }
        return readProc()
    }

    private fun readSysfs(): Pair<Long, Long>? = runCatching {
        val rx = File("/sys/class/net/$TUN_NAME/statistics/rx_bytes").readText().trim().toLong()
        val tx = File("/sys/class/net/$TUN_NAME/statistics/tx_bytes").readText().trim().toLong()
        rx to tx
    }.getOrNull()

    /** Fallback: /proc/net/dev, first interface whose name starts with "tun". */
    private fun readProc(): Pair<Long, Long>? = runCatching {
        var result: Pair<Long, Long>? = null
        File("/proc/net/dev").forEachLine { line ->
            if (result != null) return@forEachLine
            val parts = line.split(':', limit = 2)
            if (parts.size != 2) return@forEachLine
            if (!parts[0].trim().startsWith("tun")) return@forEachLine
            val numbers = parts[1].trim().split(Regex("\\s+"))
            if (numbers.size < 9) return@forEachLine
            result = numbers[0].toLong() to numbers[8].toLong()
        }
        result
    }.getOrNull()
}

object TrafficFormat {

    fun bytes(value: Long): String {
        if (value < 1024) return "$value B"
        val units = arrayOf("KB", "MB", "GB", "TB")
        var number = value.toDouble() / 1024.0
        var unit = 0
        while (number >= 1024.0 && unit < units.lastIndex) {
            number /= 1024.0
            unit++
        }
        return "%.1f %s".format(Locale.US, number, units[unit])
    }

    fun speed(bytesPerSecond: Long): String = "${bytes(bytesPerSecond)}/s"
}
