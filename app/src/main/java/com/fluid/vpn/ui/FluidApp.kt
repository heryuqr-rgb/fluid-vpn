package com.fluid.vpn.ui

import androidx.compose.animation.Crossfade
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.fluid.vpn.DnsSettingsStore
import com.fluid.vpn.LogStore
import com.fluid.vpn.Profile
import com.fluid.vpn.ProfileStore

private enum class Screen { HOME, PROFILES, EDIT, LOG, SETTINGS }

@Composable
fun FluidApp(onToggle: () -> Unit) {
    val context = LocalContext.current
    var screen by remember { mutableStateOf(Screen.HOME) }
    var profiles by remember { mutableStateOf(ProfileStore.profiles(context)) }
    var active by remember { mutableStateOf(ProfileStore.active(context)) }
    var activeId by remember { mutableStateOf(ProfileStore.activeId(context)) }
    var editing by remember { mutableStateOf<Profile?>(null) }

    fun reload() {
        profiles = ProfileStore.profiles(context)
        active = ProfileStore.active(context)
        activeId = ProfileStore.activeId(context) ?: profiles.firstOrNull()?.id
    }

    FluidBackground {
        Crossfade(targetState = screen, label = "screen") { current ->
            when (current) {
                Screen.HOME -> HomeScreen(
                    profile = active,
                    onToggle = onToggle,
                    onOpenProfile = { screen = Screen.PROFILES },
                    onOpenLogs = { screen = Screen.LOG },
                    onOpenSettings = { screen = Screen.SETTINGS },
                )

                Screen.PROFILES -> ProfilesScreen(
                    profiles = profiles,
                    activeId = activeId,
                    onSelect = { profile ->
                        ProfileStore.select(context, profile.id)
                        reload()
                    },
                    onEdit = { profile ->
                        editing = profile
                        screen = Screen.EDIT
                    },
                    onDelete = { profile ->
                        ProfileStore.remove(context, profile.id)
                        reload()
                    },
                    onCreate = {
                        editing = null
                        screen = Screen.EDIT
                    },
                    onBack = { screen = Screen.HOME },
                )

                Screen.EDIT -> ProfileScreen(
                    profile = editing ?: Profile(),
                    onSave = { updated ->
                        ProfileStore.save(context, updated)
                        reload()
                        screen = Screen.PROFILES
                    },
                    onBack = { screen = Screen.PROFILES },
                )

                Screen.LOG -> LogScreen(
                    onBack = { screen = Screen.HOME },
                    onClear = { LogStore.clear() },
                )

                Screen.SETTINGS -> SettingsScreen(
                    settings = DnsSettingsStore.load(context),
                    onSave = { settings ->
                        DnsSettingsStore.save(context, settings)
                        screen = Screen.HOME
                    },
                    onBack = { screen = Screen.HOME },
                )
            }
        }
    }
}
