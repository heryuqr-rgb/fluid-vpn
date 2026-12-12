package com.fluid.vpn

import android.content.Context

/**
 * DNS options for sing-box. Saved in SharedPreferences, read when the tunnel starts.
 */
data class DnsSettings(
    val remoteDns: String = DEFAULT_REMOTE_DNS,
    val remoteStrategy: String = STRATEGY_PREFER_IPV4,
    val useSystemDirect: Boolean = false,
    val directDns: String = DEFAULT_DIRECT_DNS,
    val directStrategy: String = STRATEGY_PREFER_IPV4,
    val useSystemBootstrap: Boolean = false,
    val bootstrapDns: String = DEFAULT_BOOTSTRAP_DNS,
    val dnsRouting: Boolean = true,
    val fakeDns: Boolean = false,
) {
    companion object {
        const val DEFAULT_REMOTE_DNS = "https://1.1.1.1/dns-query"
        const val DEFAULT_DIRECT_DNS = "https://1.1.1.1/dns-query"
        const val DEFAULT_BOOTSTRAP_DNS = "8.8.8.8"

        const val STRATEGY_PREFER_IPV4 = "prefer_ipv4"
        const val STRATEGY_IPV4_ONLY = "ipv4_only"
        const val STRATEGY_PREFER_IPV6 = "prefer_ipv6"
        const val STRATEGY_IPV6_ONLY = "ipv6_only"

        val STRATEGIES = listOf(
            STRATEGY_PREFER_IPV4,
            STRATEGY_IPV4_ONLY,
            STRATEGY_PREFER_IPV6,
            STRATEGY_IPV6_ONLY,
        )

        fun strategyLabel(value: String): String = when (value) {
            STRATEGY_IPV4_ONLY -> "Hanya IPv4"
            STRATEGY_PREFER_IPV6 -> "Utamakan IPv6"
            STRATEGY_IPV6_ONLY -> "Hanya IPv6"
            else -> "Utamakan IPv4"
        }
    }
}

/**
 * Save and load [DnsSettings].
 */
object DnsSettingsStore {

    private const val PREFS = "fluid_dns"
    private const val KEY_REMOTE = "remote"
    private const val KEY_REMOTE_STRATEGY = "remote_strategy"
    private const val KEY_SYSTEM_DIRECT = "system_direct"
    private const val KEY_DIRECT = "direct"
    private const val KEY_DIRECT_STRATEGY = "direct_strategy"
    private const val KEY_SYSTEM_BOOTSTRAP = "system_bootstrap"
    private const val KEY_BOOTSTRAP = "bootstrap"
    private const val KEY_ROUTING = "routing"
    private const val KEY_FAKE = "fake_dns"

    fun load(context: Context): DnsSettings {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val defaults = DnsSettings()
        return DnsSettings(
            remoteDns = prefs.getString(KEY_REMOTE, defaults.remoteDns) ?: defaults.remoteDns,
            remoteStrategy = normalizeStrategy(
                prefs.getString(KEY_REMOTE_STRATEGY, defaults.remoteStrategy),
            ),
            useSystemDirect = prefs.getBoolean(KEY_SYSTEM_DIRECT, defaults.useSystemDirect),
            directDns = prefs.getString(KEY_DIRECT, defaults.directDns) ?: defaults.directDns,
            directStrategy = normalizeStrategy(
                prefs.getString(KEY_DIRECT_STRATEGY, defaults.directStrategy),
            ),
            useSystemBootstrap = prefs.getBoolean(KEY_SYSTEM_BOOTSTRAP, defaults.useSystemBootstrap),
            bootstrapDns = prefs.getString(KEY_BOOTSTRAP, defaults.bootstrapDns)
                ?: defaults.bootstrapDns,
            dnsRouting = prefs.getBoolean(KEY_ROUTING, defaults.dnsRouting),
            fakeDns = prefs.getBoolean(KEY_FAKE, defaults.fakeDns),
        )
    }

    fun save(context: Context, settings: DnsSettings) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_REMOTE, settings.remoteDns)
            .putString(KEY_REMOTE_STRATEGY, normalizeStrategy(settings.remoteStrategy))
            .putBoolean(KEY_SYSTEM_DIRECT, settings.useSystemDirect)
            .putString(KEY_DIRECT, settings.directDns)
            .putString(KEY_DIRECT_STRATEGY, normalizeStrategy(settings.directStrategy))
            .putBoolean(KEY_SYSTEM_BOOTSTRAP, settings.useSystemBootstrap)
            .putString(KEY_BOOTSTRAP, settings.bootstrapDns)
            .putBoolean(KEY_ROUTING, settings.dnsRouting)
            .putBoolean(KEY_FAKE, settings.fakeDns)
            .apply()
    }

    fun normalizeStrategy(value: String?): String =
        if (value != null && value in DnsSettings.STRATEGIES) value else DnsSettings.STRATEGY_PREFER_IPV4
}
