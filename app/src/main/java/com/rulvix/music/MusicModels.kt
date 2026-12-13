package com.rulvix.music

data class MusicTrack(
    val id: String,
    val title: String,
    val artist: String,
    val thumb: String,
    val durationMs: Long
)

data class LyricWord(val startMs: Long, val text: String)

data class LyricLine(
    val startMs: Long,
    val endMs: Long,
    val text: String,
    val words: List<LyricWord> = emptyList()
)

/** Resize a YouTube Music thumbnail url (googleusercontent only; other hosts are returned unchanged). */
fun sizedThumb(url: String, px: Int): String {
    if (!url.contains("googleusercontent") && !url.contains("ggpht")) return url
    return url.replace(Regex("=w\\d+-h\\d+[^&]*$"), "=w$px-h$px-l90-rj")
}
