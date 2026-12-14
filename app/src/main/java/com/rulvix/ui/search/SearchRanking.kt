package com.rulvix.ui.search

import com.rulvix.core.model.MediaItem
import java.util.Locale

private val NON_ALNUM_REGEX = Regex("[^\\p{L}\\p{N}\\s]")
private val MULTI_SPACE_REGEX = Regex("\\s+")

internal fun normalizeSearchText(input: String): String =
    input.trim()
        .lowercase(Locale.US)
        .replace(NON_ALNUM_REGEX, " ")
        .replace(MULTI_SPACE_REGEX, " ")
        .trim()

internal fun matchesSearchTokens(title: String, query: String): Boolean {
    val rawQuery = query.trim().lowercase(Locale.US)
    val normQuery = normalizeSearchText(query)
    if (normQuery.length < 2 && rawQuery.length < 2) return false
    val rawTitle = title.trim().lowercase(Locale.US)
    val normTitle = normalizeSearchText(title)
    if (normQuery.isNotBlank() && normTitle.contains(normQuery)) return true
    if (rawQuery.isNotBlank() && rawTitle.contains(rawQuery)) return true
    val tokens = normQuery.split(' ').filter { it.isNotBlank() }
    if (tokens.isNotEmpty() && tokens.all { normTitle.contains(it) }) return true
    // "spiderman" must match "Spider-Man": compare with all separators removed.
    val compactQuery = normQuery.replace(" ", "")
    return compactQuery.length >= 4 && normTitle.replace(" ", "").contains(compactQuery)
}

private fun parseRecencyScore(item: MediaItem): Int {
    val date = item.releaseDate?.trim()
    if (!date.isNullOrBlank() && date.length >= 4) {
        val parts = date.split('-')
        val year = parts.getOrNull(0)?.toIntOrNull()
        if (year != null && year in 1800..2200) {
            val month = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 12) ?: 0
            val day = parts.getOrNull(2)?.toIntOrNull()?.coerceIn(0, 31) ?: 0
            return year * 10000 + month * 100 + day
        }
    }
    return (item.year ?: 0) * 10000
}

fun rankSearchResultsBestMatch(items: List<MediaItem>, query: String): List<MediaItem> {
    if (items.size <= 1) return items
    val rawQuery = query.trim().lowercase(Locale.US)
    val normQuery = normalizeSearchText(query)
    if (normQuery.isBlank()) {
        return items.sortedWith(
            compareByDescending<MediaItem> { com.rulvix.ui.util.CatalogQuality.tier(it) }
                .thenByDescending { if (!it.posterUrl.isNullOrBlank() && (it.rating?.toFloatOrNull() ?: 0f) > 0f) 1 else 0 }
                .thenByDescending { parseRecencyScore(it) }
                .thenByDescending { it.rating?.toFloatOrNull() ?: 0f }
                .thenBy { it.title.length }
        )
    }
    val queryTokens = normQuery.split(' ').filter { it.isNotBlank() }

    fun matchTier(item: MediaItem): Int {
        val rawTitle = item.title.trim().lowercase(Locale.US)
        val normTitle = normalizeSearchText(item.title)
        return when {
            normTitle == normQuery -> 4
            normTitle.startsWith("$normQuery ") -> 3
            normTitle.startsWith(normQuery) -> 2
            (queryTokens.isNotEmpty() && queryTokens.all { normTitle.contains(it) }) ||
                (rawQuery.isNotBlank() && rawTitle.contains(rawQuery)) -> 1
            else -> 0
        }
    }

    return items.sortedWith(
        compareByDescending<MediaItem> { com.rulvix.ui.util.CatalogQuality.tier(it) }
            .thenByDescending { matchTier(it) }
            .thenByDescending { if (!it.posterUrl.isNullOrBlank() && (it.rating?.toFloatOrNull() ?: 0f) > 0f) 1 else 0 }
            .thenByDescending { parseRecencyScore(it) }
            .thenByDescending { it.rating?.toFloatOrNull() ?: 0f }
            .thenBy { it.title.length }
    )
}

/** Optimal-string-alignment (Damerau-Levenshtein) distance with an early cut-off. */
internal fun editDistance(a: String, b: String, maxDist: Int): Int {
    if (a == b) return 0
    if (kotlin.math.abs(a.length - b.length) > maxDist) return maxDist + 1
    var prev2 = IntArray(b.length + 1)
    var prev = IntArray(b.length + 1) { it }
    var cur = IntArray(b.length + 1)
    for (i in 1..a.length) {
        cur[0] = i
        var rowMin = cur[0]
        for (j in 1..b.length) {
            val cost = if (a[i - 1] == b[j - 1]) 0 else 1
            var v = minOf(prev[j] + 1, cur[j - 1] + 1, prev[j - 1] + cost)
            if (i > 1 && j > 1 && a[i - 1] == b[j - 2] && a[i - 2] == b[j - 1]) {
                v = minOf(v, prev2[j - 2] + 1)
            }
            cur[j] = v
            if (v < rowMin) rowMin = v
        }
        if (rowMin > maxDist) return maxDist + 1
        val t = prev2; prev2 = prev; prev = cur; cur = t
    }
    return prev[b.length]
}

private fun tokenTolerance(len: Int): Int = when {
    len <= 3 -> 0
    len <= 6 -> 1
    else -> 2
}

/**
 * Typo-tolerant score: total edit distance of the query tokens against the closest title tokens
 * (a title token may also match as a prefix, so partially typed words work). Returns null if any
 * query token has no acceptable match.
 */
internal fun fuzzyTitleScore(title: String, query: String): Int? {
    val compactQuery = normalizeSearchText(query).replace(" ", "")
    if (compactQuery.length >= 4 && normalizeSearchText(title).replace(" ", "").contains(compactQuery)) return 0
    // Whole-word typos such as "sapiderman" -> "Spider-Man": compare compact forms with tolerance.
    val compactTitle = normalizeSearchText(title).replace(" ", "")
    if (compactQuery.length >= 6 && compactTitle.length >= compactQuery.length - 2) {
        val tolC = if (compactQuery.length >= 9) 2 else 1
        val head = compactTitle.take(compactQuery.length)
        val d = minOf(editDistance(compactQuery, head, tolC), editDistance(compactQuery, compactTitle, tolC))
        if (d <= tolC) return d
    }
    val q = normalizeSearchText(query).split(' ').filter { it.isNotBlank() }
    if (q.isEmpty()) return null
    val t = normalizeSearchText(title).split(' ').filter { it.isNotBlank() }
    if (t.isEmpty()) return null
    var total = 0
    for (qt in q) {
        val tol = tokenTolerance(qt.length)
        var best = Int.MAX_VALUE
        for (tt in t) {
            val full = editDistance(qt, tt, tol)
            val pre = if (tt.length > qt.length) editDistance(qt, tt.substring(0, qt.length), tol) else Int.MAX_VALUE
            val d = minOf(full, pre)
            if (d < best) best = d
            if (best == 0) break
        }
        if (best > tol) return null
        total += best
    }
    return total
}

/** Items whose titles fuzzily match the query, best first. */
fun fuzzyMatchItems(pool: List<MediaItem>, query: String, limit: Int): List<MediaItem> {
    if (normalizeSearchText(query).length < 3) return emptyList()
    return pool.asSequence()
        .mapNotNull { item -> fuzzyTitleScore(item.title, query)?.let { item to it } }
        .sortedWith(
            compareBy<Pair<MediaItem, Int>> { it.second }
                .thenByDescending { if (!it.first.posterUrl.isNullOrBlank()) 1 else 0 }
                .thenByDescending { it.first.rating?.toFloatOrNull() ?: 0f }
        )
        .map { it.first }
        .distinctBy { it.type to it.id }
        .take(limit)
        .toList()
}

/** Suggests a corrected query ("did you mean") from known titles, or null if nothing is close. */
fun suggestCorrection(pool: List<MediaItem>, query: String): String? {
    val best = fuzzyMatchItems(pool, query, 1).firstOrNull() ?: return null
    val corrected = best.title.trim()
    return corrected.takeIf { !normalizeSearchText(it).equals(normalizeSearchText(query), ignoreCase = true) }
}

private val COMPOUND_SUFFIXES = listOf("man", "woman", "verse", "boy", "girl", "land", "world", "king", "queen", "wars", "stone", "fall", "bird")

/**
 * Alternative spellings for run-together words, e.g. "spiderman" -> "spider-man", "spider man".
 */
fun compoundVariants(query: String): List<String> {
    val q = query.trim().lowercase(Locale.US)
    if (q.contains(' ') || q.contains('-') || q.length < 6) return emptyList()
    val out = ArrayList<String>()
    for (suffix in COMPOUND_SUFFIXES) {
        if (q.endsWith(suffix) && q.length - suffix.length >= 3) {
            val head = q.dropLast(suffix.length)
            out += "$head-$suffix"
            out += "$head $suffix"
        }
    }
    return out.distinct()
}
