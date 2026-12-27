package com.irisvr.player.library

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * One entry inside a playlist.
 */
data class PlaylistItem(
    val uri: String,
    val title: String,
)

/**
 * SharedPreferences-backed playlist store: a name -> ordered list of playable URIs.
 * Lean by design; swap for a database if playlists ever grow.
 */
class PlaylistStore(context: Context) {

    private val appContext = context.applicationContext
    private val prefs by lazy {
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    fun names(): List<String> = prefs.all.keys.toList().sorted()

    fun create(name: String) {
        if (name.isNotBlank() && !prefs.contains(name)) {
            prefs.edit().putString(name, JSONArray().toString()).apply()
        }
    }

    fun delete(name: String) {
        prefs.edit().remove(name).apply()
    }

    fun add(name: String, uri: String, title: String) {
        if (!prefs.contains(name)) return
        val items = read(name)
        if (items.any { it.uri == uri }) return
        write(name, items + PlaylistItem(uri, title))
    }

    fun items(name: String): List<PlaylistItem> = read(name)

    private fun read(name: String): List<PlaylistItem> {
        val raw = prefs.getString(name, null) ?: return emptyList()
        val items = mutableListOf<PlaylistItem>()
        runCatching {
            val array = JSONArray(raw)
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                items += PlaylistItem(
                    uri = obj.getString(KEY_URI),
                    title = obj.optString(KEY_TITLE, obj.getString(KEY_URI)),
                )
            }
        }
        return items
    }

    private fun write(name: String, items: List<PlaylistItem>) {
        val array = JSONArray()
        items.forEach { item ->
            array.put(
                JSONObject()
                    .put(KEY_URI, item.uri)
                    .put(KEY_TITLE, item.title),
            )
        }
        prefs.edit().putString(name, array.toString()).apply()
    }

    companion object {
        private const val PREFS_NAME = "playlists"
        private const val KEY_URI = "uri"
        private const val KEY_TITLE = "title"
    }
}
