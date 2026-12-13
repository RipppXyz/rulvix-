package com.rulvix.music

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.abs

data class LyricsResult(val lines: List<LyricLine>, val synced: Boolean)

/** Lyrics from LRCLIB (free, synced) plus line-by-line translation. */
object LyricsRepository {
    private val http = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()
    private val cache = HashMap<String, LyricsResult>()
    private val tsRegex = Regex("""\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?]""")
    private val wordRegex = Regex("""<(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?>""")

    fun targetLanguage(): String =
        when (val l = Locale.getDefault().language) {
            "in" -> "id"
            "iw" -> "he"
            else -> l
        }

    suspend fun load(track: MusicTrack): LyricsResult? = withContext(Dispatchers.IO) {
        synchronized(cache) { cache[track.id] }?.let { return@withContext it }
        val title = track.title.replace(Regex("""\s*[(\[].*?[)\]]"""), "").trim().ifBlank { track.title }
        val artist = track.artist.split(",", "&", " x ").firstOrNull()?.trim().orEmpty()
        val seconds = track.durationMs / 1000
        val obj = runCatching { fetchExact(title, artist, seconds) }.getOrNull()
            ?: runCatching { fetchSearch(title, artist, seconds) }.getOrNull()
            ?: return@withContext null
        val synced = obj.optString("syncedLyrics").takeIf { it.isNotBlank() && it != "null" }
        val plain = obj.optString("plainLyrics").takeIf { it.isNotBlank() && it != "null" }
        val result = when {
            synced != null -> parseLrc(synced).takeIf { it.isNotEmpty() }?.let { LyricsResult(it, true) }
            plain != null -> LyricsResult(
                plain.lines().filter { it.isNotBlank() }.map { LyricLine(-1L, -1L, it.trim()) },
                false
            )
            else -> null
        } ?: return@withContext null
        synchronized(cache) { cache[track.id] = result }
        result
    }

    private fun get(url: String): String? {
        val req = Request.Builder().url(url).header("User-Agent", "Rulvix Music").build()
        http.newCall(req).execute().use { r -> return if (r.isSuccessful) r.body?.string() else null }
    }

    private fun fetchExact(title: String, artist: String, seconds: Long): JSONObject? {
        val url = "https://lrclib.net/api/get".toHttpUrl().newBuilder()
            .addQueryParameter("track_name", title)
            .addQueryParameter("artist_name", artist)
            .apply { if (seconds > 0) addQueryParameter("duration", seconds.toString()) }
            .build().toString()
        return get(url)?.let { JSONObject(it) }
    }

    private fun fetchSearch(title: String, artist: String, seconds: Long): JSONObject? {
        val url = "https://lrclib.net/api/search".toHttpUrl().newBuilder()
            .addQueryParameter("q", "$title $artist".trim())
            .build().toString()
        val arr = JSONArray(get(url) ?: return null)
        val all = (0 until arr.length()).mapNotNull { arr.optJSONObject(it) }
            .filter { it.optString("syncedLyrics").isNotBlank() && it.optString("syncedLyrics") != "null" }
        return all.firstOrNull { seconds <= 0 || abs(it.optDouble("duration", 0.0) - seconds) <= 4 } ?: all.firstOrNull()
    }

    private fun toMs(m: String, s: String, f: String?): Long {
        val frac = when (f?.length ?: 0) {
            0 -> 0L
            1 -> f!!.toLong() * 100
            2 -> f!!.toLong() * 10
            else -> f!!.take(3).toLong()
        }
        return m.toLong() * 60_000 + s.toLong() * 1000 + frac
    }

    fun parseLrc(raw: String): List<LyricLine> {
        data class Raw(val start: Long, val text: String, val words: List<LyricWord>)
        val rows = ArrayList<Raw>()
        for (line in raw.lines()) {
            val stamps = tsRegex.findAll(line).toList()
            if (stamps.isEmpty()) continue
            val body = line.substring(stamps.last().range.last + 1)
            val tags = wordRegex.findAll(body).toList()
            val words = ArrayList<LyricWord>()
            var text = body.trim()
            if (tags.isNotEmpty()) {
                for ((i, t) in tags.withIndex()) {
                    val end = if (i + 1 < tags.size) tags[i + 1].range.first else body.length
                    val seg = body.substring(t.range.last + 1, end)
                    if (seg.isNotEmpty()) {
                        val g = t.groupValues
                        words.add(LyricWord(toMs(g[1], g[2], g[3].ifEmpty { null }), seg))
                    }
                }
                text = words.joinToString("") { it.text }.trim()
            }
            for (s in stamps) {
                val g = s.groupValues
                rows.add(Raw(toMs(g[1], g[2], g[3].ifEmpty { null }), text, words))
            }
        }
        rows.sortBy { it.start }
        val out = ArrayList<LyricLine>()
        for ((i, r) in rows.withIndex()) {
            if (r.text.isBlank()) continue
            val end = rows.getOrNull(i + 1)?.start ?: (r.start + 4000)
            out.add(LyricLine(r.start, maxOf(end, r.start + 500), r.text, r.words))
        }
        return out
    }

    // ---- translation (Google Translate public endpoint) ----

    /** Returns one translated string per input line, or null when the lyrics are already in the target language. */
    suspend fun translate(lines: List<String>, target: String): List<String>? = withContext(Dispatchers.IO) {
        val result = ArrayList<String>(lines.size)
        var firstChunk = true
        for (chunk in lines.chunked(30)) {
            val (texts, detected) = translateChunk(chunk, target) ?: return@withContext null
            if (firstChunk && detected != null && detected.substringBefore('-') == target.substringBefore('-')) {
                return@withContext null
            }
            firstChunk = false
            result.addAll(texts)
        }
        result
    }

    private fun translateChunk(chunk: List<String>, target: String): Pair<List<String>, String?>? {
        val single = requestTranslation(chunk.joinToString("\n"), target) ?: return null
        if (single.first.size == chunk.size) return single
        // Line count drifted: translate line by line.
        val each = chunk.map { requestTranslation(it, target)?.first?.joinToString(" ").orEmpty() }
        return each to single.second
    }

    private fun requestTranslation(text: String, target: String): Pair<List<String>, String?>? {
        return try {
            val req = Request.Builder()
                .url("https://translate.googleapis.com/translate_a/single?client=gtx&sl=auto&tl=$target&dt=t")
                .header("User-Agent", "Mozilla/5.0")
                .post(FormBody.Builder().add("q", text).build())
                .build()
            http.newCall(req).execute().use { r ->
                if (!r.isSuccessful) return null
                val root = JSONArray(r.body?.string().orEmpty())
                val segs = root.getJSONArray(0)
                val sb = StringBuilder()
                for (i in 0 until segs.length()) sb.append(segs.getJSONArray(i).optString(0))
                val detected = if (root.length() > 2) root.optString(2) else null
                sb.toString().split("\n") to detected
            }
        } catch (e: Exception) {
            null
        }
    }
}
