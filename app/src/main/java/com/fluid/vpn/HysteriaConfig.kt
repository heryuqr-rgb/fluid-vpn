package com.fluid.vpn

import org.json.JSONArray
import org.json.JSONObject

/**
 * Builds a sing-box config with a hysteria2 outbound and a TUN inbound.
 */
object HysteriaConfig {

    fun build(
        profile: Profile,
        dnsSettings: DnsSettings = DnsSettings(),
        mtu: Int = 1400,
    ): String {
        val root = JSONObject()

        root.put("log", JSONObject().put("level", "info").put("timestamp", true))

        val proxy = JSONObject()
            .put("type", "hysteria2")
            .put("tag", "proxy")
            .put("server", profile.server)
            .put("server_port", profile.port)
            .put("password", profile.password)

        val tls = JSONObject().put("enabled", true).put("alpn", JSONArray().put("h3"))
        if (profile.sni.isNotBlank()) tls.put("server_name", profile.sni)
        if (profile.insecure) tls.put("insecure", true)
        proxy.put("tls", tls)

        if (profile.obfsType.isNotBlank()) {
            proxy.put(
                "obfs",
                JSONObject().put("type", profile.obfsType).put("password", profile.obfsPassword),
            )
        }

        val outbounds = JSONArray()
        outbounds.put(proxy)
        outbounds.put(JSONObject().put("type", "direct").put("tag", "direct"))
        root.put("outbounds", outbounds)

        root.put("dns", buildDns(profile, dnsSettings))

        val tun = JSONObject()
            .put("type", "tun")
            .put("tag", "tun-in")
            .put("address", JSONArray().put("172.19.0.1/30").put("fdfe:dcba:9876::1/126"))
            .put("mtu", mtu)
            .put("auto_route", true)
            .put("strict_route", false)
            .put("stack", "gvisor")
        root.put("inbounds", JSONArray().put(tun))

        val route = JSONObject()
            .put("final", "proxy")
            .put("auto_detect_interface", true)
        if (dnsSettings.dnsRouting) {
            route.put(
                "rules",
                JSONArray().put(JSONObject().put("protocol", "dns").put("action", "hijack-dns")),
            )
        }
        // Domains from Fake DNS must reach the proxy, so resolve them with the remote DNS.
        route.put(
            "default_domain_resolver",
            if (dnsSettings.dnsRouting) "remote" else "bootstrap",
        )
        root.put("route", route)

        return root.toString(2)
    }

    /**
     * DNS block with remote, direct and bootstrap servers, optional Fake DNS.
     */
    private fun buildDns(profile: Profile, settings: DnsSettings): JSONObject {
        val servers = JSONArray()

        val bootstrap = if (settings.useSystemBootstrap) {
            JSONObject().put("type", "local").put("tag", "bootstrap")
        } else {
            // The bootstrap server must be an IP, so it can be reached without DNS.
            dnsServer(
                tag = "bootstrap",
                raw = settings.bootstrapDns,
                detour = "direct",
                resolver = null,
                fallbackIp = DnsSettings.DEFAULT_BOOTSTRAP_DNS,
            )
        }

        val direct = if (settings.useSystemDirect) {
            JSONObject().put("type", "local").put("tag", "direct")
        } else {
            dnsServer(
                tag = "direct",
                raw = settings.directDns,
                detour = "direct",
                resolver = "bootstrap",
            )
        }

        val remote = dnsServer(
            tag = "remote",
            raw = settings.remoteDns,
            detour = "proxy",
            resolver = "bootstrap",
        )

        servers.put(bootstrap).put(direct).put(remote)

        val fake = settings.fakeDns && settings.dnsRouting
        if (fake) {
            servers.put(
                JSONObject()
                    .put("type", "fakeip")
                    .put("tag", "fakeip")
                    .put("inet4_range", "198.18.0.0/15")
                    .put("inet6_range", "fc00::/18"),
            )
        }

        val dns = JSONObject()
            .put("servers", servers)
            .put("final", "remote")
            .put("strategy", settings.remoteStrategy)
            .put("independent_cache", true)

        val rules = JSONArray()

        // Resolve the VPN server host name outside the tunnel. No DNS loop.
        if (!isIpAddress(profile.server)) {
            rules.put(
                JSONObject()
                    .put("domain", JSONArray().put(profile.server))
                    .put("action", "route")
                    .put("server", "bootstrap")
                    .put("strategy", settings.directStrategy),
            )
        }

        if (fake) {
            rules.put(
                JSONObject()
                    .put("query_type", JSONArray().put("A").put("AAAA"))
                    .put("action", "route")
                    .put("server", "fakeip"),
            )
        }

        if (rules.length() > 0) dns.put("rules", rules)
        return dns
    }

    /**
     * Turns an address like `https://1.1.1.1/dns-query` or `tls://dns.example` into a
     * sing-box 1.12 DNS server. Empty or `local` means the system resolver.
     */
    private fun dnsServer(
        tag: String,
        raw: String,
        detour: String,
        resolver: String?,
        fallbackIp: String = DnsSettings.DEFAULT_BOOTSTRAP_DNS,
    ): JSONObject {
        var text = raw.trim()
        if (text.isEmpty() || text == "local" || text == "system") {
            return JSONObject().put("type", "local").put("tag", tag)
        }

        if (resolver == null) {
            // Bootstrap must be an IP. Use UDP DNS when a domain was given.
            val host = hostOf(text)
            if (host.isBlank() || !isIpAddress(host)) {
                text = "udp://$fallbackIp"
            }
        }

        val lower = text.lowercase()
        val type = when {
            lower.startsWith("h3://") -> "h3"
            lower.startsWith("https://") || lower.startsWith("http://") -> "https"
            lower.startsWith("tls://") -> "tls"
            lower.startsWith("quic://") -> "quic"
            lower.startsWith("tcp://") -> "tcp"
            else -> "udp"
        }

        val withoutScheme = text.substringAfter("://", text)
        val authority = withoutScheme.substringBefore('/')
        val path = if (withoutScheme.contains('/')) {
            "/" + withoutScheme.substringAfter('/')
        } else {
            ""
        }

        val host = hostOf(text)
        val port = portOf(authority)

        val server = JSONObject().put("type", type).put("tag", tag)
        if (host.isBlank()) return JSONObject().put("type", "local").put("tag", tag)
        server.put("server", host)
        if (port > 0) server.put("server_port", port)
        if (path.isNotBlank() && (type == "https" || type == "h3")) server.put("path", path)

        server.put("detour", detour)
        if (resolver != null && !isIpAddress(host)) server.put("domain_resolver", resolver)
        return server
    }

    private fun hostOf(text: String): String {
        val withoutScheme = text.substringAfter("://", text)
        val authority = withoutScheme.substringBefore('/')
        return when {
            authority.startsWith("[") -> authority.substringAfter('[').substringBefore(']')
            authority.count { it == ':' } == 1 -> authority.substringBefore(':')
            else -> authority
        }.trim()
    }

    private fun portOf(authority: String): Int = when {
        authority.startsWith("[") -> authority.substringAfter("]:", "").toIntOrNull() ?: 0
        authority.count { it == ':' } == 1 -> authority.substringAfter(':').toIntOrNull() ?: 0
        else -> 0
    }

    private fun isIpAddress(host: String): Boolean =
        host.matches(Regex("^[0-9.]+$")) || host.contains(':')
}
