package com.fluid.vpn.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fluid.vpn.HysteriaLink
import com.fluid.vpn.Profile

@Composable
fun ProfileScreen(
    profile: Profile,
    onSave: (Profile) -> Unit,
    onBack: () -> Unit,
) {
    var name by remember { mutableStateOf(profile.name) }
    var server by remember { mutableStateOf(profile.server) }
    var port by remember { mutableStateOf(profile.port.toString()) }
    var password by remember { mutableStateOf(profile.password) }
    var sni by remember { mutableStateOf(profile.sni) }
    var testUrl by remember { mutableStateOf(profile.testUrl) }
    var insecure by remember { mutableStateOf(profile.insecure) }
    var link by remember { mutableStateOf("") }
    var notice by remember { mutableStateOf("") }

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
            Text("Profil", color = Mist, fontSize = 24.sp, fontWeight = FontWeight.SemiBold)
            GlassPill("Kembali", onBack)
        }

        Spacer(Modifier.height(16.dp))

        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
        ) {
            GlassCard(Modifier.fillMaxWidth()) {
                Text("Server Hysteria2", color = Mist, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                Field(name, { name = it }, "Nama profil")
                Field(server, { server = it }, "Alamat server")
                Field(port, { port = it.filter { c -> c.isDigit() } }, "Port", KeyboardType.Number)
                Field(password, { password = it }, "Password", secret = true)
                Field(sni, { sni = it }, "SNI (opsional)")
                Field(testUrl, { testUrl = it }, "URL tes / pinger")
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Lewati verifikasi TLS", color = Mist, fontSize = 14.sp)
                        Text(
                            "Aktifkan bila sertifikat server memakai self-signed",
                            color = Mist.copy(alpha = 0.45f),
                            fontSize = 11.sp,
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Switch(
                        checked = insecure,
                        onCheckedChange = { insecure = it },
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

            Spacer(Modifier.height(14.dp))

            GlassCard(Modifier.fillMaxWidth()) {
                Text("Impor tautan", color = Mist, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                Field(link, { link = it }, "hysteria2://…")
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    SolidButton("Impor") {
                        val parsed = HysteriaLink.parse(link)
                        if (parsed == null) {
                            notice = "Tautan tidak valid"
                        } else {
                            name = parsed.name
                            server = parsed.server
                            port = parsed.port.toString()
                            password = parsed.password
                            sni = parsed.sni
                            insecure = parsed.insecure
                            testUrl = parsed.testUrl
                            notice = "Tautan dibaca"
                        }
                    }
                }
                if (notice.isNotBlank()) {
                    Text(notice, color = Aqua.copy(alpha = 0.85f), fontSize = 12.sp)
                }
            }

            Spacer(Modifier.height(20.dp))

            SolidButton("Simpan profil", Modifier.fillMaxWidth()) {
                val cleaned = server.trim().removePrefix("https://").removePrefix("http://").trim('/')
                onSave(
                    profile.copy(
                        name = name.trim().ifBlank { if (cleaned.isBlank()) "Hysteria2" else cleaned },
                        server = cleaned,
                        port = port.toIntOrNull()?.takeIf { it in 1..65535 } ?: 443,
                        password = password,
                        sni = sni.trim(),
                        insecure = insecure,
                        testUrl = testUrl.trim().ifBlank { Profile.DEFAULT_TEST_URL },
                    ),
                )
            }

            Spacer(Modifier.height(28.dp))
        }
    }
}

@Composable
private fun Field(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    keyboard: KeyboardType = KeyboardType.Text,
    secret: Boolean = false,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = keyboard),
        visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None,
        shape = RoundedCornerShape(16.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = Mist,
            unfocusedTextColor = Mist,
            focusedContainerColor = Color.White.copy(alpha = 0.05f),
            unfocusedContainerColor = Color.White.copy(alpha = 0.03f),
            focusedBorderColor = Aqua.copy(alpha = 0.7f),
            unfocusedBorderColor = Color.White.copy(alpha = 0.14f),
            focusedLabelColor = Aqua,
            unfocusedLabelColor = Mist.copy(alpha = 0.5f),
            cursorColor = Aqua,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
    )
}

@Composable
internal fun SolidButton(
    text: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(
                Brush.horizontalGradient(
                    listOf(Aqua.copy(alpha = 0.9f), Violet.copy(alpha = 0.9f)),
                ),
            )
            .border(1.dp, Color.White.copy(alpha = 0.3f), RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 22.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = Color(0xFF06101C), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    }
}
