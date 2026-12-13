package com.rulvix.music

import android.net.Uri
import androidx.media3.datasource.DataSpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/** Minimal YouTube Music client: search + audio stream lookup (InnerTube). */
object YtMusicApi {
    const val VR_UA =
        "com.google.android.apps.youtube.vr.oculus/1.61.48 (Linux; U; Android 12; en_US; Quest 3; Build/SQ3A.220605.009.A1; Cronet/132.0.6808.3)"
    private const val WEB_UA =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/130.0.0.0 Safari/537.36"
    private const val SONGS_FILTER = "EgWKAQIIAWoKEAkQBRAKEAMQBA=="
    private val JSON = "application/json".toMediaType()

    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    private class CachedUrl(val url: String, val expiresAt: Long)
    private val urlCache = ConcurrentHashMap<String, CachedUrl>()

    suspend fun search(query: String): List<MusicTrack> = withContext(Dispatchers.IO) {
        val body = JSONObject()
            .put(
                "context",
                JSONObject().put(
                    "client",
                    JSONObject()
                        .put("clientName", "WEB_REMIX")
                        .put("clientVersion", "1.20241127.01.00")
                        .put("hl", "id")
                        .put("gl", "ID")
                )
            )
            .put("query", query)
            .put("params", SONGS_FILTER)
        val req = Request.Builder()
            .url("https://music.youtube.com/youtubei/v1/search?prettyPrint=false")
            .header("User-Agent", WEB_UA)
            .header("Origin", "https://music.youtube.com")
            .header("Referer", "https://music.youtube.com/")
            .post(body.toString().toRequestBody(JSON))
            .build()
        http.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IOException("search http ${resp.code}")
            val root = JSONObject(resp.body?.string().orEmpty())
            val items = ArrayList<JSONObject>()
            collect(root, "musicResponsiveListItemRenderer", items)
            items.mapNotNull { parseItem(it) }.distinctBy { it.id }
        }
    }

    private fun collect(node: Any?, key: String, out: MutableList<JSONObject>) {
        when (node) {
            is JSONObject -> {
                val keys = node.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val v = node.opt(k)
                    if (k == key && v is JSONObject) out.add(v) else collect(v, key, out)
                }
            }
            is JSONArray -> for (i in 0 until node.length()) collect(node.opt(i), key, out)
        }
    }

    private fun findString(node: Any?, key: String): String? {
        when (node) {
            is JSONObject -> {
                if (node.has(key) && node.opt(key) is String) return node.getString(key)
                val keys = node.keys()
                while (keys.hasNext()) {
                    findString(node.opt(keys.next()), key)?.let { return it }
                }
            }
            is JSONArray -> for (i in 0 until node.length()) findString(node.opt(i), key)?.let { return it }
        }
        return null
    }

    private fun runsOf(col: JSONObject?): List<String> {
        val runs = col?.optJSONObject("musicResponsiveListItemFlexColumnRenderer")
            ?.optJSONObject("text")?.optJSONArray("runs") ?: return emptyList()
        return (0 until runs.length()).mapNotNull { runs.optJSONObject(it)?.optString("text") }
    }

    private fun parseItem(item: JSONObject): MusicTrack? {
        val id = item.optJSONObject("playlistItemData")?.optString("videoId")?.takeIf { it.isNotBlank() }
            ?: findString(item, "videoId") ?: return null
        val cols = item.optJSONArray("flexColumns") ?: return null
        val title = runsOf(cols.optJSONObject(0)).firstOrNull()?.takeIf { it.isNotBlank() } ?: return null
        var parts = runsOf(cols.optJSONObject(1)).filter { it.trim() != "•" && it.isNotBlank() }
        if (parts.firstOrNull() in listOf("Song", "Lagu", "Video", "Single", "EP")) parts = parts.drop(1)
        val artist = parts.firstOrNull().orEmpty()
        val dur = parts.lastOrNull { Regex("\\d+:\\d{2}(:\\d{2})?").matches(it) }
        val thumbs = item.optJSONObject("thumbnail")?.optJSONObject("musicThumbnailRenderer")
            ?.optJSONObject("thumbnail")?.optJSONArray("thumbnails")
        val thumb = thumbs?.optJSONObject(thumbs.length() - 1)?.optString("url").orEmpty()
        return MusicTrack(id, title, artist, sizedThumb(thumb, 544), parseDuration(dur))
    }

    private fun parseDuration(s: String?): Long {
        if (s == null) return 0L
        val p = s.split(":").mapNotNull { it.toLongOrNull() }
        return when (p.size) {
            2 -> (p[0] * 60 + p[1]) * 1000
            3 -> (p[0] * 3600 + p[1] * 60 + p[2]) * 1000
            else -> 0L
        }
    }

    // ---- stream lookup (blocking; called from the player's loader thread) ----

    fun invalidate(id: String) {
        urlCache.remove(id)
    }

    fun resolveSpec(spec: DataSpec): DataSpec {
        if (spec.uri.scheme != "ytm") return spec
        val id = spec.uri.lastPathSegment ?: throw IOException("bad ytm uri")
        return spec.withUri(Uri.parse(streamUrl(id)))
    }

    private fun streamUrl(id: String): String {
        val now = System.currentTimeMillis()
        urlCache[id]?.let { if (it.expiresAt > now) return it.url }
        val body = JSONObject()
            .put(
                "context",
                JSONObject().put(
                    "client",
                    JSONObject()
                        .put("clientName", "ANDROID_VR")
                        .put("clientVersion", "1.61.48")
                        .put("deviceMake", "Oculus")
                        .put("deviceModel", "Quest 3")
                        .put("androidSdkVersion", 32)
                        .put("osName", "Android")
                        .put("osVersion", "12")
                        .put("hl", "en")
                        .put("gl", "US")
                )
            )
            .put("videoId", id)
            .put("contentCheckOk", true)
            .put("racyCheckOk", true)
        val req = Request.Builder()
            .url("https://www.youtube.com/youtubei/v1/player?prettyPrint=false")
            .header("User-Agent", VR_UA)
            .header("X-YouTube-Client-Name", "28")
            .header("X-YouTube-Client-Version", "1.61.48")
            .post(body.toString().toRequestBody(JSON))
            .build()
        http.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IOException("player http ${resp.code}")
            val root = JSONObject(resp.body?.string().orEmpty())
            val sd = root.optJSONObject("streamingData") ?: throw IOException("no streamingData")
            val fmts = sd.optJSONArray("adaptiveFormats") ?: throw IOException("no formats")
            var best: JSONObject? = null
            for (i in 0 until fmts.length()) {
                val f = fmts.optJSONObject(i) ?: continue
                val mime = f.optString("mimeType")
                if (!mime.startsWith("audio/") || !f.has("url")) continue
                val isMp4 = mime.startsWith("audio/mp4")
                val bestIsMp4 = best?.optString("mimeType")?.startsWith("audio/mp4") == true
                if (best == null ||
                    (isMp4 && !bestIsMp4) ||
                    (isMp4 == bestIsMp4 && f.optInt("bitrate") > best.optInt("bitrate"))
                ) best = f
            }
            val url = best?.optString("url")?.takeIf { it.isNotBlank() } ?: throw IOException("no audio url")
            val ttl = sd.optString("expiresInSeconds", "3600").toLongOrNull() ?: 3600L
            urlCache[id] = CachedUrl(url, now + (ttl - 120) * 1000)
            return url
        }
    }
}
