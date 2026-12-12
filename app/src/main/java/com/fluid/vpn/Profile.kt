package com.fluid.vpn

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.net.URI
import java.net.URLDecoder
import java.util.UUID

data class Profile(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "Hysteria2",
    val server: String = "",
    val port: Int = 443,
    val password: String = "",
    val sni: String = "",
    val insecure: Boolean = false,
    val obfsType: String = "",
    val obfsPassword: String = "",
    val testUrl: String = DEFAULT_TEST_URL,
) {
    companion object {
        const val DEFAULT_TEST_URL = "https://www.gstatic.com/generate_204"
    }

    val isValid: Boolean
        get() = server.isNotBlank() && password.isNotBlank()

    val endpoint: String
        get() = if (server.isBlank()) "-" else "$server:$port"

    val title: String
        get() = name.ifBlank { server.ifBlank { "Hysteria2" } }
}

/**
 * Stores a list of profiles and the active one.
 */
object ProfileStore {

    private const val PREFS = "fluid_profiles"
    private const val LEGACY_PREFS = "fluid_profile"
    private const val KEY_LIST = "list"
    private const val KEY_ACTIVE = "active_id"

    fun profiles(context: Context): List<Profile> {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_LIST, null)
        if (raw.isNullOrBlank()) {
            val migrated = migrate(context) ?: return emptyList()
            write(context, listOf(migrated), migrated.id)
            return listOf(migrated)
        }
        return runCatching { decode(raw) }.getOrDefault(emptyList())
    }

    fun activeId(context: Context): String? =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_ACTIVE, null)

    fun active(context: Context): Profile {
        val list = profiles(context)
        val id = activeId(context)
        return list.firstOrNull { it.id == id } ?: list.firstOrNull() ?: Profile()
    }

    fun select(context: Context, id: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_ACTIVE, id)
            .apply()
    }

    /** Adds a new profile or updates one with the same id. The profile becomes active. */
    fun save(context: Context, profile: Profile) {
        val list = profiles(context).toMutableList()
        val index = list.indexOfFirst { it.id == profile.id }
        if (index >= 0) list[index] = profile else list.add(profile)
        write(context, list, profile.id)
    }

    fun remove(context: Context, id: String) {
        val list = profiles(context).filterNot { it.id == id }
        val nextActive = if (activeId(context) == id) list.firstOrNull()?.id else activeId(context)
        write(context, list, nextActive)
    }

    private fun write(context: Context, list: List<Profile>, activeId: String?) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(KEY_LIST, encode(list).toString())
            .apply {
                if (activeId == null) remove(KEY_ACTIVE) else putString(KEY_ACTIVE, activeId)
            }
            .apply()
    }

    private fun encode(list: List<Profile>): JSONArray {
        val array = JSONArray()
        list.forEach { profile ->
            array.put(
                JSONObject()
                    .put("id", profile.id)
                    .put("name", profile.name)
                    .put("server", profile.server)
                    .put("port", profile.port)
                    .put("password", profile.password)
                    .put("sni", profile.sni)
                    .put("insecure", profile.insecure)
                    .put("obfs", profile.obfsType)
                    .put("obfs_password", profile.obfsPassword)
                    .put("test_url", profile.testUrl),
            )
        }
        return array
    }

    private fun decode(raw: String): List<Profile> {
        val array = JSONArray(raw)
        val list = ArrayList<Profile>(array.length())
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            list.add(
                Profile(
                    id = item.optString("id").ifBlank { UUID.randomUUID().toString() },
                    name = item.optString("name", "Hysteria2"),
                    server = item.optString("server"),
                    port = item.optInt("port", 443),
                    password = item.optString("password"),
                    sni = item.optString("sni"),
                    insecure = item.optBoolean("insecure", false),
                    obfsType = item.optString("obfs"),
                    obfsPassword = item.optString("obfs_password"),
                    testUrl = item.optString("test_url", Profile.DEFAULT_TEST_URL),
                ),
            )
        }
        return list
    }

    /** Reads the old single-profile storage once. */
    private fun migrate(context: Context): Profile? {
        val old = context.getSharedPreferences(LEGACY_PREFS, Context.MODE_PRIVATE)
        val server = old.getString("server", "") ?: ""
        if (server.isBlank()) return null
        return Profile(
            name = old.getString("name", "Hysteria2") ?: "Hysteria2",
            server = server,
            port = old.getInt("port", 443),
            password = old.getString("password", "") ?: "",
            sni = old.getString("sni", "") ?: "",
            insecure = old.getBoolean("insecure", false),
            obfsType = old.getString("obfs", "") ?: "",
            obfsPassword = old.getString("obfs_password", "") ?: "",
            testUrl = old.getString("test_url", Profile.DEFAULT_TEST_URL)
                ?: Profile.DEFAULT_TEST_URL,
        )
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
