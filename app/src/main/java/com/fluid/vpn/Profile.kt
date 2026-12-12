package com.fluid.vpn

import android.content.Context
import java.net.URI
import java.net.URLDecoder

data class Profile(
    val name: String = "Hysteria2",
    val server: String = "",
    val port: Int = 443,
    val password: String = "",
    val sni: String = "",
    val insecure: Boolean = false,
    val obfsType: String = "",
    val obfsPassword: String = "",
) {
    val isValid: Boolean
        get() = server.isNotBlank() && password.isNotBlank()

    val endpoint: String
        get() = if (server.isBlank()) "-" else "$server:$port"
}

object ProfileStore {

    private const val PREFS = "fluid_profile"

    fun load(context: Context): Profile {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return Profile(
            name = p.getString("name", "Hysteria2") ?: "Hysteria2",
            server = p.getString("server", "") ?: "",
            port = p.getInt("port", 443),
            password = p.getString("password", "") ?: "",
            sni = p.getString("sni", "") ?: "",
            insecure = p.getBoolean("insecure", false),
            obfsType = p.getString("obfs", "") ?: "",
            obfsPassword = p.getString("obfs_password", "") ?: "",
        )
    }

    fun save(context: Context, profile: Profile) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString("name", profile.name)
            .putString("server", profile.server)
            .putInt("port", profile.port)
            .putString("password", profile.password)
            .putString("sni", profile.sni)
            .putBoolean("insecure", profile.insecure)
            .putString("obfs", profile.obfsType)
            .putString("obfs_password", profile.obfsPassword)
            .apply()
    }
}

/**
 * Reads a hysteria2:// or hy2:// share link.
 */
object HysteriaLink {

    fun parse(raw: String): Profile? {
        val text = raw.trim()
        if (!text.startsWith("hysteria2://") && !text.startsWith("hy2://")) return null
        val normalized = if (text.startsWith("hy2://")) "hysteria2://" + text.removePrefix("hy2://") else text

        val uri = try {
            URI(normalized)
        } catch (e: Exception) {
            return null
        }

        val host = uri.host ?: return null
        val userInfo = uri.userInfo ?: return null
        val password = decode(userInfo.substringAfter(':', userInfo))

        val query = HashMap<String, String>()
        uri.rawQuery?.split('&')?.forEach { pair ->
            if (pair.isBlank()) return@forEach
            val key = pair.substringBefore('=')
            val value = pair.substringAfter('=', "")
            query[key] = decode(value)
        }

        val sni = query["sni"] ?: query["peer"] ?: ""
        val insecure = query["insecure"] == "1" || query["insecure"] == "true"
        val obfs = query["obfs"] ?: ""
        val obfsPassword = query["obfs-password"] ?: query["obfs_password"] ?: ""
        val name = uri.fragment?.let { decode(it) } ?: "Hysteria2"

        return Profile(
            name = name,
            server = host,
            port = if (uri.port > 0) uri.port else 443,
            password = password,
            sni = sni,
            insecure = insecure,
            obfsType = obfs,
            obfsPassword = obfsPassword,
        )
    }

    private fun decode(value: String): String =
        try {
            URLDecoder.decode(value, "UTF-8")
        } catch (e: Exception) {
            value
        }
}
