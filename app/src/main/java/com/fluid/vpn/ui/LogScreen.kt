package com.fluid.vpn.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fluid.vpn.LogStore

@Composable
fun LogScreen(onBack: () -> Unit, onClear: () -> Unit) {
    // Read the version first, so the list redraws on every new log line.
    LogStore.version
    val entries = LogStore.snapshot()

    Column(
        Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .padding(horizontal = 22.dp),
    ) {
        Spacer(Modifier.height(18.dp))

        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Log", color = Mist, fontSize = 24.sp, fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassPill(if (LogStore.paused) "Lanjut" else "Jeda") { LogStore.togglePaused() }
                GlassPill("Hapus", onClear)
                GlassPill("Kembali", onBack)
            }
        }

        Spacer(Modifier.height(14.dp))

        if (LogStore.paused) {
            Text(
                "Log dijeda. Baris baru tetap masuk di belakang.",
                color = Aqua.copy(alpha = 0.8f),
                fontSize = 11.sp,
            )
            Spacer(Modifier.height(8.dp))
        }

        if (entries.isEmpty()) {
            GlassCard(Modifier.fillMaxWidth()) {
                Text(
                    "Belum ada log.",
                    color = Mist.copy(alpha = 0.55f),
                    fontSize = 13.sp,
                )
            }
        } else {
            GlassCard(Modifier.fillMaxWidth().weight(1f)) {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    reverseLayout = true,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    // Newest first feeds a reversed list, so the newest line sits at the bottom.
                    items(entries.asReversed()) { entry ->
                        Row(Modifier.fillMaxWidth()) {
                            Text(
                                LogStore.formatTime(entry.time),
                                color = Mist.copy(alpha = 0.35f),
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                entry.tag,
                                color = tagColor(entry.tag),
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Medium,
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                entry.message,
                                color = Mist.copy(alpha = 0.85f),
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(22.dp))
    }
}

private fun tagColor(tag: String): Color = when (tag) {
    "vpn" -> Aqua
    "net" -> Violet
    "error" -> Rose
    else -> Mint
}
