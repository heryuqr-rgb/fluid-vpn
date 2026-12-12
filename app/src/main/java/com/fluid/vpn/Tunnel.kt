package com.fluid.vpn

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Small in-process tunnel state. The service writes it, the UI reads it.
 */
object Tunnel {

    enum class Status { STOPPED, CONNECTING, CONNECTED, ERROR }

    var status by mutableStateOf(Status.STOPPED)
        private set

    var detail by mutableStateOf("")
        private set

    var since by mutableStateOf(0L)
        private set

    fun connecting() {
        status = Status.CONNECTING
        detail = ""
        since = 0L
    }

    fun connected() {
        status = Status.CONNECTED
        detail = ""
        since = System.currentTimeMillis()
    }

    fun stopped() {
        status = Status.STOPPED
        detail = ""
        since = 0L
    }

    fun failed(message: String) {
        status = Status.ERROR
        detail = message
        since = 0L
    }
}
