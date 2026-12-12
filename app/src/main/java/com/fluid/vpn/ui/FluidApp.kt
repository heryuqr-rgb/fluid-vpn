package com.fluid.vpn.ui

import androidx.compose.animation.Crossfade
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.fluid.vpn.Profile
import com.fluid.vpn.ProfileStore

@Composable
fun FluidApp(
    onToggle: () -> Unit,
    onSaveProfile: (Profile) -> Unit,
) {
    val context = LocalContext.current
    var showProfile by remember { mutableStateOf(false) }
    var profile by remember { mutableStateOf(ProfileStore.load(context)) }

    FluidBackground {
        Crossfade(targetState = showProfile, label = "screen") { profileOpen ->
            if (profileOpen) {
                ProfileScreen(
                    profile = profile,
                    onSave = { updated ->
                        profile = updated
                        onSaveProfile(updated)
                        showProfile = false
                    },
                    onBack = { showProfile = false },
                )
            } else {
                HomeScreen(
                    profile = profile,
                    onToggle = onToggle,
                    onOpenProfile = { showProfile = true },
                )
            }
        }
    }
}
