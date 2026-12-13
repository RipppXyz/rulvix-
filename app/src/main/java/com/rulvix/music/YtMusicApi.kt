package com.rulvix.music

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/** One playable song as shown in the Music tab. */
data class MusicTrack(
    val id: String,
    val title: String,
    val artist: String,
    val artworkUrl: String?
)

/**
 * Minimal YouTube Music client (search + audio stream lookup).
 * Uses the public InnerTube endpoints, the same ones the YouTube Music web/VR clients call.
 * Stream lookup may need updating if YouTube changes those clients.
 */
object YtMusicApi {
    const val VR_USER_AGENT =
        "com.google.android.apps.youtube.vr.oculus/1.60.19 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip"

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()
    private val json = "application/json".toMediaType()
    private val streamCache = HashMap<String, Pair<String, Long>>()

    private fun post(url: String, body: JSONObject, userAgent: String): JSONObject {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", userAgent)
            .header("Origin", "https://music.youtube.com")
            .post(body.toString().toRequestBody(json))
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("HTTP ${resp.code}")
            return JSONObject(resp.body?.string().orEmpty())
        }
    }

    fun search(query: String): List<MusicTrack> {
        val ctx = JSONObject().put(
            "client",
            JSONObject().put("clientName", "WEB_REMIX").put("clientVersion", "1.20241127.01.00").put("hl", "en")
        )
        val body = JSONObject().put("context", ctx).put("query", query)
        val root = post(
            "https://music.youtube.com/youtubei/v1/search?prettyPrint=false",
            body,
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/131.0 Safari/537.36"
        )
        val out = ArrayList<MusicTrack>()
        val seen = HashSet<String>()
        collect(root, "musicResponsiveListItemRenderer") { item ->
            val id = item.optJSONObject("playlistItemData")?.optString("videoId").orEmpty()
            if (id.isNotBlank() && seen.add(id)) {
                val flex = item.optJSONArray("flexColumns")
                val title = flex?.runsText(0, firstOnly = true).orEmpty()
                val sub = flex?.runsText(1, firstOnly = false).orEmpty()
                val artist = sub.split(" • ").filter { it.isNotBlank() }
                    .let { parts -> if (parts.size > 1) parts[1] else parts.firstOrNull().orEmpty() }
                val thumbs = item.optJSONObject("thumbnail")
                    ?.optJSONObject("musicThumbnailRenderer")
                    ?.optJSONObject("thumbnail")
                    ?.optJSONArray("thumbnails")
                val art = thumbs?.optJSONObject((thumbs.length() - 1).coerceAtLeast(0))?.optString("url")
                if (title.isNotBlank()) out += MusicTrack(id, title, artist, art?.let { upscale(it) })
            }
        }
        return out
    }

    /** Direct audio URL for a video id (cached ~5 hours). */
    @Synchronized
    fun streamUrl(videoId: String): String {
        val cached = streamCache[videoId]
        if (cached != null && System.currentTimeMillis() < cached.second) return cached.first
        val ctx = JSONObject().put(
            "client",
            JSONObject()
                .put("clientName", "ANDROID_VR").put("clientVersion", "1.60.19")
                .put("deviceMake", "Oculus").put("deviceModel", "Quest 3")
                .put("androidSdkVersion", 32).put("osName", "Android").put("osVersion", "12L")
                .put("hl", "en")
        )
        val body = JSONObject().put("context", ctx).put("videoId", videoId)
            .put("contentCheckOk", true).put("racyCheckOk", true)
        val root = post("https://www.youtube.com/youtubei/v1/player?prettyPrint=false", body, VR_USER_AGENT)
        val formats = root.optJSONObject("streamingData")?.optJSONArray("adaptiveFormats") ?: JSONArray()
        var best: JSONObject? = null
        for (i in 0 until formats.length()) {
            val f = formats.getJSONObject(i)
            if (!f.optString("mimeType").startsWith("audio/") || f.optString("url").isBlank()) continue
            val isMp4 = f.optString("mimeType").contains("mp4")
            val bestIsMp4 = best?.optString("mimeType")?.contains("mp4") == true
            if (best == null || (isMp4 && !bestIsMp4) ||
                (isMp4 == bestIsMp4 && f.optInt("bitrate") > best.optInt("bitrate"))
            ) best = f
        }
        val url = best?.optString("url").orEmpty()
        if (url.isBlank()) error("No playable audio stream")
        streamCache[videoId] = url to (System.currentTimeMillis() + 5 * 3600_000L)
        return url
    }

    private fun upscale(url: String): String =
        if (url.contains("=w") && url.contains("-h")) url.replace(Regex("=w\\d+-h\\d+"), "=w544-h544") else url

    private fun JSONArray.runsText(col: Int, firstOnly: Boolean): String {
        val runs = optJSONObject(col)?.optJSONObject("musicResponsiveListItemFlexColumnRenderer")
            ?.optJSONObject("text")?.optJSONArray("runs") ?: return ""
        val sb = StringBuilder()
        for (i in 0 until runs.length()) {
            sb.append(runs.getJSONObject(i).optString("text"))
            if (firstOnly) break
        }
        return sb.toString()
    }

    private fun collect(node: Any?, key: String, onFound: (JSONObject) -> Unit) {
        when (node) {
            is JSONObject -> {
                val keys = node.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val v = node.opt(k)
                    if (k == key && v is JSONObject) onFound(v) else collect(v, key, onFound)
                }
            }
            is JSONArray -> for (i in 0 until node.length()) collect(node.opt(i), key, onFound)
        }
    }
}
