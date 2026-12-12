package com.fluid.vpn

import android.Manifest
import android.content.Intent
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import com.fluid.vpn.ui.FluidApp
import com.fluid.vpn.ui.FluidTheme

class MainActivity : ComponentActivity() {

    private val vpnPermission =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == RESULT_OK) {
                startTunnel()
            } else {
                Tunnel.failed("Izin VPN ditolak")
            }
        }

    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        setContent {
            FluidTheme {
                FluidApp(
                    onToggle = { toggleTunnel() },
                    onSaveProfile = { profile -> ProfileStore.save(this, profile) },
                )
            }
        }
    }

    private fun toggleTunnel() {
        when (Tunnel.status) {
            Tunnel.Status.CONNECTED, Tunnel.Status.CONNECTING -> FluidVpnService.stop(this)
            else -> {
                val intent: Intent? = VpnService.prepare(this)
                if (intent != null) {
                    vpnPermission.launch(intent)
                } else {
                    startTunnel()
                }
            }
        }
    }

    private fun startTunnel() {
        val profile = ProfileStore.load(this)
        if (!profile.isValid) {
            Tunnel.failed("Isi server dan password dulu")
            return
        }
        FluidVpnService.start(this)
    }
}
