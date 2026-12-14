package com.rulvix.ui.util

import com.rulvix.core.model.MediaItem
import com.rulvix.core.model.ReleaseStatus
import java.time.LocalDate

/**
 * Quality rules for TMDB-backed lists: hide titles that are unreleased AND have no poster,
 * and push posterless / pre-2010 titles below fresh, popular ones.
 */
object CatalogQuality {
    const val MODERN_FROM_YEAR = 2010

    fun hasPoster(item: MediaItem): Boolean = !item.posterUrl.isNullOrBlank()

    fun isUnreleased(item: MediaItem): Boolean {
        if (item.releaseStatus == ReleaseStatus.UPCOMING) return true
        val today = LocalDate.now()
        val date = item.releaseDate?.trim()?.take(10)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        if (date != null) return date.isAfter(today)
        val y = item.year
        return y != null && y > today.year
    }

    fun isModern(item: MediaItem): Boolean {
        val y = item.year ?: item.releaseDate?.take(4)?.toIntOrNull()
        return y != null && y >= MODERN_FROM_YEAR
    }

    /** 2 = poster + 2010 or newer, 1 = poster but old/unknown year, 0 = no poster. */
    fun tier(item: MediaItem): Int = when {
        !hasPoster(item) -> 0
        isModern(item) -> 2
        else -> 1
    }

    /** Drops items that are unreleased and have no poster. */
    fun List<MediaItem>.dropGhosts(): List<MediaItem> =
        filterNot { !hasPoster(it) && isUnreleased(it) }

    /** Stable sort: good titles first, original (popularity) order kept inside each tier. */
    fun List<MediaItem>.freshFirst(): List<MediaItem> = sortedByDescending { tier(it) }

    /** For rows where order is meaningful (Top 10): only drop ghosts, never reorder. */
    fun List<MediaItem>.cleanKeepOrder(): List<MediaItem> = dropGhosts()

    /** For normal rows: drop ghosts and move posterless titles to the end (stable). */
    fun List<MediaItem>.cleanRow(): List<MediaItem> {
        val ok = dropGhosts()
        return ok.filter { hasPoster(it) } + ok.filterNot { hasPoster(it) }
    }
}
