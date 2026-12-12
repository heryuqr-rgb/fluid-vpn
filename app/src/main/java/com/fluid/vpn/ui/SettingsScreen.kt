package com.fluid.vpn.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fluid.vpn.DnsSettings

/**
 * DNS settings: remote server, direct server, bootstrap, DNS routing and Fake DNS.
 */
@Composable
fun SettingsScreen(
    settings: DnsSettings,
    onSave: (DnsSettings) -> Unit,
    onBack: () -> Unit,
) {
    var remoteDns by remember { mutableStateOf(settings.remoteDns) }
    var remoteStrategy by remember { mutableStateOf(settings.remoteStrategy) }
    var useSystemDirect by remember { mutableStateOf(settings.useSystemDirect) }
    var directDns by remember { mutableStateOf(settings.directDns) }
    var directStrategy by remember { mutableStateOf(settings.directStrategy) }
    var useSystemBootstrap by remember { mutableStateOf(settings.useSystemBootstrap) }
    var bootstrapDns by remember { mutableStateOf(settings.bootstrapDns) }
    var dnsRouting by remember { mutableStateOf(settings.dnsRouting) }
    var fakeDns by remember { mutableStateOf(settings.fakeDns) }

    Column(
        Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .imePadding()
            .padding(horizontal = 22.dp),
    ) {
        Spacer(Modifier.height(18.dp))
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Pengaturan DNS", color = Mist, fontSize = 24.sp, fontWeight = FontWeight.SemiBold)
            GlassPill("Kembali", onBack)
        }

        Spacer(Modifier.height(14.dp))

        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
        ) {
            GlassCard(Modifier.fillMaxWidth()) {
                Text("DNS jarak jauh", color = Mist, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Dipakai untuk semua kueri di dalam terowongan.",
                    color = Mist.copy(alpha = 0.45f),
                    fontSize = 11.sp,
                )
                Spacer(Modifier.height(8.dp))
                DnsField(remoteDns, { remoteDns = it }, "Alamat DNS jarak jauh")
                StrategyPicker(remoteStrategy) { remoteStrategy = it }
            }

            Spacer(Modifier.height(14.dp))

            GlassCard(Modifier.fillMaxWidth()) {
                Text("DNS langsung", color = Mist, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Untuk nama server dan kueri di luar proxy.",
                    color = Mist.copy(alpha = 0.45f),
                    fontSize = 11.sp,
                )
                DnsToggle(
                    title = "Gunakan DNS sistem sebagai DNS langsung",
                    hint = "Pakai DNS dari jaringan, bukan server di bawah.",
                    checked = useSystemDirect,
                    onChecked = { useSystemDirect = it },
                )
                DnsField(
                    value = if (useSystemDirect) "DNS sistem" else directDns,
                    onValueChange = { directDns = it },
                    label = "Alamat DNS langsung",
                    enabled = !useSystemDirect,
                )
                StrategyPicker(directStrategy, enabled = !useSystemDirect) { directStrategy = it }
            }

            Spacer(Modifier.height(14.dp))

            GlassCard(Modifier.fillMaxWidth()) {
                Text("DNS bootstrap", color = Mist, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Mencari alamat IP server DNS dan server VPN.",
                    color = Mist.copy(alpha = 0.45f),
                    fontSize = 11.sp,
                )
                DnsToggle(
                    title = "Gunakan DNS sistem sebagai DNS bootstrap",
                    hint = "Pakai DNS dari jaringan untuk bootstrap.",
                    checked = useSystemBootstrap,
                    onChecked = { useSystemBootstrap = it },
                )
                DnsField(
                    value = if (useSystemBootstrap) "DNS sistem" else bootstrapDns,
                    onValueChange = { bootstrapDns = it },
                    label = "Alamat DNS bootstrap (IP)",
                    keyboard = KeyboardType.Text,
                    enabled = !useSystemBootstrap,
                )
            }

            Spacer(Modifier.height(14.dp))

            GlassCard(Modifier.fillMaxWidth()) {
                Text("Perutean", color = Mist, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                DnsToggle(
                    title = "Aktifkan perutean DNS",
                    hint = "Kueri DNS aplikasi diambil alih oleh tunnel.",
                    checked = dnsRouting,
                    onChecked = { dnsRouting = it },
                )
                DnsToggle(
                    title = "Aktifkan DNS palsu (Fake DNS)",
                    hint = "Domain dijawab dengan IP palsu, lalu diteruskan ke proxy. Perlu perutean DNS.",
                    checked = fakeDns,
                    onChecked = { fakeDns = it },
                )
                if (fakeDns && !dnsRouting) {
                    Text(
                        "Fake DNS tidak jalan tanpa perutean DNS.",
                        color = Rose.copy(alpha = 0.9f),
                        fontSize = 11.sp,
                    )
                }
            }

            Spacer(Modifier.height(18.dp))

            SolidButton("Simpan pengaturan", Modifier.fillMaxWidth()) {
                onSave(
                    DnsSettings(
                        remoteDns = remoteDns.trim().ifBlank { DnsSettings.DEFAULT_REMOTE_DNS },
                        remoteStrategy = remoteStrategy,
                        useSystemDirect = useSystemDirect,
                        directDns = directDns.trim().ifBlank { DnsSettings.DEFAULT_DIRECT_DNS },
                        directStrategy = directStrategy,
                        useSystemBootstrap = useSystemBootstrap,
                        bootstrapDns = bootstrapDns.trim().ifBlank { DnsSettings.DEFAULT_BOOTSTRAP_DNS },
                        dnsRouting = dnsRouting,
                        fakeDns = fakeDns,
                    ),
                )
            }

            Spacer(Modifier.height(10.dp))
            Text(
                "Putuskan lalu sambungkan lagi agar pengaturan dipakai.",
                color = Mist.copy(alpha = 0.4f),
                fontSize = 11.sp,
            )

            Spacer(Modifier.height(28.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StrategyPicker(
    value: String,
    enabled: Boolean = true,
    onChange: (String) -> Unit,
) {
    Spacer(Modifier.height(6.dp))
    Text(
        "Strategi kueri",
        color = Mist.copy(alpha = 0.45f),
        fontSize = 11.sp,
    )
    Spacer(Modifier.height(6.dp))
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        DnsSettings.STRATEGIES.forEach { item ->
            val selected = item == value
            Text(
                text = DnsSettings.strategyLabel(item),
                color = if (!enabled) Mist.copy(alpha = 0.3f) else if (selected) Ink else Mist,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(
                        if (selected && enabled) Aqua.copy(alpha = 0.9f)
                        else Color.White.copy(alpha = 0.07f),
                    )
                    .border(1.dp, Color.White.copy(alpha = 0.2f), CircleShape)
                    .clickable(enabled = enabled) { onChange(item) }
                    .padding(horizontal = 14.dp, vertical = 7.dp),
            )
        }
    }
}

@Composable
private fun DnsToggle(
    title: String,
    hint: String,
    checked: Boolean,
    onChecked: (Boolean) -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = Mist, fontSize = 14.sp)
            Text(hint, color = Mist.copy(alpha = 0.45f), fontSize = 11.sp)
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onChecked,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Ink,
                checkedTrackColor = Aqua,
                uncheckedThumbColor = Mist.copy(alpha = 0.7f),
                uncheckedTrackColor = Color.White.copy(alpha = 0.1f),
                uncheckedBorderColor = Color.White.copy(alpha = 0.2f),
            ),
        )
    }
}

@Composable
private fun DnsField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    keyboard: KeyboardType = KeyboardType.Uri,
    enabled: Boolean = true,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = true,
        enabled = enabled,
        keyboardOptions = KeyboardOptions(keyboardType = keyboard),
        shape = RoundedCornerShape(16.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = Mist,
            unfocusedTextColor = Mist,
            disabledTextColor = Mist.copy(alpha = 0.4f),
            focusedContainerColor = Color.White.copy(alpha = 0.05f),
            unfocusedContainerColor = Color.White.copy(alpha = 0.03f),
            disabledContainerColor = Color.White.copy(alpha = 0.02f),
            focusedBorderColor = Aqua.copy(alpha = 0.7f),
            unfocusedBorderColor = Color.White.copy(alpha = 0.14f),
            disabledBorderColor = Color.White.copy(alpha = 0.08f),
            focusedLabelColor = Aqua,
            unfocusedLabelColor = Mist.copy(alpha = 0.5f),
            disabledLabelColor = Mist.copy(alpha = 0.3f),
            cursorColor = Aqua,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
    )
}
