package com.irisvr.player.library

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * One saved network stream or server URL.
 */
data class ServerEntry(
    val name: String,
    val url: String,
)

/**
 * SharedPreferences-backed list of saved stream/server URLs.
 */
class ServerStore(context: Context) {

    private val appContext = context.applicationContext
    private val prefs by lazy {
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    fun entries(): List<ServerEntry> {
        val raw = prefs.getString(KEY_SERVERS, null) ?: return emptyList()
        val entries = mutableListOf<ServerEntry>()
        runCatching {
            val array = JSONArray(raw)
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                entries += ServerEntry(
                    name = obj.optString(KEY_NAME, obj.getString(KEY_URL)),
                    url = obj.getString(KEY_URL),
                )
            }
        }
        return entries
    }

    fun add(name: String, url: String) {
        val current = entries().filterNot { it.url == url }
        write(current + ServerEntry(name.ifBlank { hostOf(url) }, url))
    }

    fun remove(url: String) {
        write(entries().filterNot { it.url == url })
    }

    private fun write(entries: List<ServerEntry>) {
        val array = JSONArray()
        entries.forEach { entry ->
            array.put(
                JSONObject()
                    .put(KEY_NAME, entry.name)
                    .put(KEY_URL, entry.url),
            )
        }
        prefs.edit().putString(KEY_SERVERS, array.toString()).apply()
    }

    private fun hostOf(url: String): String =
        runCatching { java.net.URI(url).host ?: url }.getOrDefault(url)

    companion object {
        private const val PREFS_NAME = "servers"
        private const val KEY_SERVERS = "servers"
        private const val KEY_NAME = "name"
        private const val KEY_URL = "url"
    }
}
