package com.fluid.vpn

import org.json.JSONArray
import org.json.JSONObject

/**
 * Builds a sing-box config with a hysteria2 outbound and a TUN inbound.
 */
object HysteriaConfig {

    fun build(profile: Profile, mtu: Int = 1400): String {
        val root = JSONObject()

        root.put("log", JSONObject().put("level", "warn").put("timestamp", false))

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

        val remote = JSONObject()
            .put("tag", "remote")
            .put("address", "https://1.1.1.1/dns-query")
            .put("detour", "proxy")
        val bootstrap = JSONObject()
            .put("tag", "bootstrap")
            .put("address", "8.8.8.8")
            .put("detour", "direct")

        val dns = JSONObject()
            .put("servers", JSONArray().put(remote).put(bootstrap))
            .put("final", "remote")
            .put("strategy", "prefer_ipv4")

        // Resolve the server host name outside the tunnel. No DNS loop.
        if (!isIpAddress(profile.server)) {
            val rule = JSONObject()
                .put("domain", JSONArray().put(profile.server))
                .put("server", "bootstrap")
            dns.put("rules", JSONArray().put(rule))
        }
        root.put("dns", dns)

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
            .put("rules", JSONArray().put(JSONObject().put("protocol", "dns").put("action", "hijack-dns")))
            .put("final", "proxy")
            .put("auto_detect_interface", false)
            .put("default_domain_resolver", "bootstrap")
        root.put("route", route)

        return root.toString(2)
    }

    private fun isIpAddress(host: String): Boolean =
        host.matches(Regex("^[0-9.]+$")) || host.contains(':')
}
