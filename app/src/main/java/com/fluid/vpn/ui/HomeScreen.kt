package com.fluid.vpn.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fluid.vpn.Profile
import com.fluid.vpn.TrafficFormat
import com.fluid.vpn.Tunnel
import kotlinx.coroutines.delay

@Composable
fun HomeScreen(
    profile: Profile,
    onToggle: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenLogs: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val status = Tunnel.status
    val detail = Tunnel.detail
    val since = Tunnel.since

    var elapsed by remember { mutableStateOf(0L) }
    LaunchedEffect(status, since) {
        if (status == Tunnel.Status.CONNECTED) {
            while (true) {
                elapsed = (System.currentTimeMillis() - since) / 1000L
                delay(1000L)
            }
        } else {
            elapsed = 0L
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .padding(horizontal = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(18.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(
                    text = "FLUID",
                    color = Mist,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 8.sp,
                )
                Text(
                    text = "HYSTERIA2 TUNNEL",
                    color = Mist.copy(alpha = 0.45f),
                    fontSize = 10.sp,
                    letterSpacing = 3.sp,
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            GlassPill("Profil", onOpenProfile)
            GlassPill("Log", onOpenLogs)
            GlassPill("Setelan", onOpenSettings)
        }

        Spacer(Modifier.weight(1f))

        PowerOrb(status, onToggle)

        Spacer(Modifier.height(16.dp))

        Text(
            text = statusTitle(status),
            color = statusColor(status),
            fontSize = 26.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = statusHint(status, detail, elapsed, profile),
            color = Mist.copy(alpha = 0.55f),
            fontSize = 13.sp,
            textAlign = TextAlign.Center,
        )

        Spacer(Modifier.weight(1f))

        GlassCard(Modifier.fillMaxWidth()) {
            InfoRow("SERVER", profile.endpoint)
            InfoRow("PROTOKOL", "Hysteria2")
            InfoRow(
                "STATUS",
                when (status) {
                    Tunnel.Status.CONNECTED -> "Tersambung"
                    Tunnel.Status.CONNECTING -> "Menyambungkan"
                    Tunnel.Status.ERROR -> "Gagal"
                    else -> "Terputus"
                },
            )
            InfoRow("DURASI", if (elapsed > 0) formatDuration(elapsed) else "-")
            InfoRow("UNDUH (RX)", trafficValue(status, Tunnel.rxSpeed, Tunnel.rxBytes))
            InfoRow("UNGGAH (TX)", trafficValue(status, Tunnel.txSpeed, Tunnel.txBytes))
        }

        Spacer(Modifier.height(22.dp))
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 9.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            color = Mist.copy(alpha = 0.45f),
            fontSize = 10.sp,
            letterSpacing = 2.sp,
            fontWeight = FontWeight.Medium,
        )
        Spacer(Modifier.width(16.dp))
        Text(
            text = value,
            color = Mist,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private fun statusTitle(status: Tunnel.Status): String = when (status) {
    Tunnel.Status.CONNECTED -> "Tersambung"
    Tunnel.Status.CONNECTING -> "Menyambungkan"
    Tunnel.Status.ERROR -> "Gagal"
    else -> "Siap"
}

private fun statusColor(status: Tunnel.Status): Color = when (status) {
    Tunnel.Status.CONNECTED -> Mint
    Tunnel.Status.CONNECTING -> Aqua
    Tunnel.Status.ERROR -> Rose
    else -> Mist
}

private fun statusHint(
    status: Tunnel.Status,
    detail: String,
    elapsed: Long,
    profile: Profile,
): String = when (status) {
    Tunnel.Status.CONNECTED -> "Lalu lintas aman • ${formatDuration(elapsed)}"
    Tunnel.Status.CONNECTING -> "Membuka terowongan…"
    Tunnel.Status.ERROR -> detail.ifBlank { "Periksa profil lalu coba lagi" }
    else -> if (profile.isValid) "Ketuk tombol untuk menyambung" else "Isi profil dulu"
}

private fun trafficValue(status: Tunnel.Status, speed: Long, total: Long): String =
    if (status == Tunnel.Status.CONNECTED) {
        "${TrafficFormat.speed(speed)} • ${TrafficFormat.bytes(total)}"
    } else {
        "-"
    }

private fun formatDuration(seconds: Long): String {
    val hour = seconds / 3600
    val minute = (seconds % 3600) / 60
    val second = seconds % 60
    return if (hour > 0) {
        "%d:%02d:%02d".format(hour, minute, second)
    } else {
        "%02d:%02d".format(minute, second)
    }
}
