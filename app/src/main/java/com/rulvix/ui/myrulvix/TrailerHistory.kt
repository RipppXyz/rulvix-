package com.rulvix.ui.myrulvix

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Remembers the trailers the user has watched (shown on My Rulvix- under "Trailers You Have Watched"). */
object TrailerHistory {
    data class Entry(val id: String, val title: String, val posterUrl: String?, val type: String)

    private const val PREFS = "rulvix_trailer_history"
    private const val KEY = "items"
    private const val MAX = 30

    fun record(context: Context, id: String, title: String, posterUrl: String?, type: String) {
        try {
            val current = read(context).filter { it.id != id }
            val updated = listOf(Entry(id, title, posterUrl, type)) + current
            val arr = JSONArray()
            updated.take(MAX).forEach {
                arr.put(
                    JSONObject()
                        .put("id", it.id)
                        .put("title", it.title)
                        .put("poster", it.posterUrl ?: "")
                        .put("type", it.type)
                )
            }
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, arr.toString()).apply()
        } catch (_: Exception) {
        }
    }

    fun read(context: Context): List<Entry> =
        try {
            val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null) ?: "[]"
            val arr = JSONArray(raw)
            (0 until arr.length()).map {
                val o = arr.getJSONObject(it)
                Entry(o.getString("id"), o.getString("title"), o.optString("poster").ifBlank { null }, o.optString("type", "MOVIE"))
            }
        } catch (_: Exception) {
            emptyList()
        }
}
